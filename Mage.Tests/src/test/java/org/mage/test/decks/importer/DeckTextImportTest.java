package org.mage.test.decks.importer;

import mage.cards.decks.DeckCardLists;
import mage.cards.decks.importer.CardLookup;
import mage.cards.decks.importer.MtgaImporter;
import mage.cards.decks.importer.PlainTextDeckImporter;
import mage.cards.decks.importer.TxtDeckImporter;
import mage.cards.repository.CardCriteria;
import mage.cards.repository.CardInfo;
import mage.util.DeckUtil;
import org.junit.Assert;
import org.junit.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Deck lists pasted from deck sites: section and card marks of MTGA, Moxfield and Archidekt exports
 *
 * @author Alex Alvarez
 */
public class DeckTextImportTest {

    private final List<String> lookedUpSetCodes = new ArrayList<>();

    private final FakeCardLookup lookup = new FakeCardLookup() {
        @Override
        public List<CardInfo> lookupCardInfo(CardCriteria criteria) {
            lookedUpSetCodes.addAll(criteria.getSetCodes());
            return super.lookupCardInfo(criteria);
        }
    };

    /**
     * Imports the text as XMage's clipboard import does: the temp file's extension selects the importer
     */
    private DeckCardLists importText(String text, StringBuilder errors) {
        return importText(text, errors, lookup);
    }

    private DeckCardLists importText(String text, StringBuilder errors, CardLookup lookup) {
        String file = DeckUtil.writeDeckTextToTempFile(text);
        Assert.assertNotNull(file);
        try {
            PlainTextDeckImporter importer = file.endsWith(".mtga")
                    ? new MtgaImporter() {
                @Override
                public CardLookup getCardLookup() {
                    return lookup;
                }
            }
                    : new TxtDeckImporter(false) {
                @Override
                public CardLookup getCardLookup() {
                    return lookup;
                }
            };
            return importer.importDeck(file, errors, false);
        } finally {
            new File(file).delete();
        }
    }

    private DeckCardLists importText(String text) {
        StringBuilder errors = new StringBuilder();
        DeckCardLists deck = importText(text, errors);
        Assert.assertEquals("", errors.toString());
        return deck;
    }

    @Test
    public void detectsListsWithSetCodesAsMtga() {
        Assert.assertTrue(MtgaImporter.isMTGA("Commander\n1 Lagrella, the Magpie"));
        Assert.assertTrue(MtgaImporter.isMTGA("1 Sol Ring (C21) 263\n1 Forest"));
        Assert.assertTrue(MtgaImporter.isMTGA("1x Sol Ring (c21) 263 [Ramp]\n1x Forest (dmu) 277 [Land]"));
        Assert.assertFalse(MtgaImporter.isMTGA("1x Sol Ring [Ramp]\n1x Forest"));
        Assert.assertFalse(MtgaImporter.isMTGA("1 Sol Ring\n98 Forest"));
    }

    @Test
    public void readsArchidektCategoriesAndAmounts() {
        DeckCardLists deck = importText("Commander\n"
                + "1x Lagrella, the Magpie (snc) 196 [Commander{top}]\n"
                + "\n"
                + "Mainboard\n"
                + "1x Sol Ring (c21) 263 [Ramp]\n"
                + "98x Forest (dmu) 277 [Land]\n"
                + "1x Llanowar Elves (dom) 168 [Maybeboard{noDeck}{noPrice}]");
        TestDeckChecker.checker()
                .addMain("Sol Ring")
                .addMain("Forest", 98)
                .addSide("Lagrella, the Magpie")
                .verify(deck, 99, 1);
        // set codes are upper case in XMage's database
        Assert.assertTrue(lookedUpSetCodes.toString(), lookedUpSetCodes.contains("SNC"));
        Assert.assertFalse(lookedUpSetCodes.toString(), lookedUpSetCodes.contains("snc"));
    }

    @Test
    public void readsTheArchidektCommanderMark() {
        // plain text list
        TestDeckChecker.checker()
                .addMain("Sol Ring")
                .addMain("Forest", 98)
                .addSide("Lagrella, the Magpie")
                .verify(importText("1x Lagrella, the Magpie *CMDR*\n1x Sol Ring\n98 Forest"), 99, 1);

        // list with set codes
        TestDeckChecker.checker()
                .addMain("Sol Ring")
                .addMain("Forest", 98)
                .addSide("Atraxa, Praetors' Voice")
                .verify(importText("1x Atraxa, Praetors' Voice (cm2) 10 *CMDR*\n1x Sol Ring (c21) 263\n98x Forest (dmu) 277"), 99, 1);
    }

    @Test
    public void readsACommanderHeadingWithoutABlankLine() {
        TestDeckChecker.checker()
                .addMain("Sol Ring")
                .addMain("Forest", 98)
                .addSide("Nicol Bolas, the Ravager")
                .verify(importText("1 Sol Ring\n98 Forest\n// Commander\n1 Nicol Bolas, the Ravager // Nicol Bolas, the Arisen"), 99, 1);
        TestDeckChecker.checker()
                .addMain("Sol Ring")
                .addSide("Lagrella, the Magpie")
                .verify(importText("1 Sol Ring\n//Commanders\n1 Lagrella, the Magpie"), 1, 1);
    }

    @Test
    public void readsCategoriesInPlainTextLists() {
        TestDeckChecker.checker()
                .addMain("Sol Ring")
                .addSide("Lagrella, the Magpie")
                .verify(importText("1x Sol Ring [Ramp]\n1x Lagrella, the Magpie [Commander{top}]\n1x Rancor [Maybeboard{noDeck}]"), 1, 1);
    }

    @Test
    public void leavesOutTheMaybeboard() {
        TestDeckChecker.checker()
                .addMain("Sol Ring")
                .addMain("Forest", 98)
                .addSide("Lagrella, the Magpie")
                .verify(importText("Commander\n1 Lagrella, the Magpie\n\nDeck\n1 Sol Ring\n98 Forest\n\nMaybeboard\n1 Llanowar Elves\n\n1 Rancor"), 99, 1);
    }

    @Test
    public void countsACommanderListedInBothSectionsOnce() {
        TestDeckChecker.checker()
                .addMain("Forest", 99)
                .addSide("Lagrella, the Magpie")
                .verify(importText("Commander\n1 Lagrella, the Magpie\n\nDeck\n1 Lagrella, the Magpie\n99 Forest"), 99, 1);

        TestDeckChecker.checker()
                .addMain("Forest", 99)
                .addSide("Lagrella, the Magpie")
                .verify(importText("Deck\n1 Lagrella, the Magpie\n99 Forest\n\nCommander\n1 Lagrella, the Magpie"), 99, 1);
    }

    @Test
    public void keepsTheMtgoSideboardCommander() {
        TestDeckChecker.checker()
                .addMain("Sol Ring")
                .addMain("Forest", 98)
                .addSide("Lagrella, the Magpie")
                .verify(importText("1 Sol Ring\n98 Forest\n\n1 Lagrella, the Magpie"), 99, 1);
    }

    @Test
    public void findsTwoPartCardsByTheirFullOrMainName() {
        // as Moxfield and Archidekt export them: an adventure under both names, a split card under its full name
        CardLookup cards = new FakeCardLookup(false)
                .addCard("Lagrella, the Magpie")
                .addCard("Skycoach Conductor")
                .addCard("Fire // Ice");
        StringBuilder errors = new StringBuilder();
        DeckCardLists deck = importText("Commander\n1 Lagrella, the Magpie\n\nDeck\n"
                + "1 Skycoach Conductor // All Aboard\n1 Fire // Ice", errors, cards);
        Assert.assertEquals("", errors.toString());
        Assert.assertEquals(2, deck.getCards().size());
        Assert.assertEquals("Skycoach Conductor", deck.getCards().get(0).getCardName());
        Assert.assertEquals("Fire // Ice", deck.getCards().get(1).getCardName());
    }

    @Test
    public void reportsTextWithoutCards() {
        StringBuilder errors = new StringBuilder();
        DeckCardLists deck = importText("   ", errors);
        Assert.assertTrue(deck.getCards().isEmpty());
        Assert.assertTrue(errors.toString(), errors.toString().contains("can't find any cards"));
    }
}
