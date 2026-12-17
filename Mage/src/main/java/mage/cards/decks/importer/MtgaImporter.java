package mage.cards.decks.importer;

import com.google.common.collect.ImmutableMap;
import mage.cards.decks.CardNameUtil;
import mage.cards.decks.DeckCardInfo;
import mage.cards.decks.DeckCardLists;
import mage.cards.repository.CardInfo;

import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deck import: MTGA official app
 */
public class MtgaImporter extends PlainTextDeckImporter {

    private static final Map<String, String> SET_REMAPPING = ImmutableMap.of("DAR", "DOM");

    // example:
    // 4 Accumulated Knowledge (A25) 40
    // 4 Accumulated Knowledge
    public static final Pattern MTGA_PATTERN = Pattern.compile(
            "(\\p{Digit}+)" +
                    "\\p{javaWhitespace}+" +
                    "(" + CardNameUtil.CARD_NAME_PATTERN.pattern() + ")" +
                    "(?:\\p{javaWhitespace}+\\()?" +
                    "(\\p{Alnum}+)?" +
                    "(?:\\)\\p{javaWhitespace}+)?" +
                    "(\\p{Graph}+)?");

    private enum Section {
        MAIN, SIDEBOARD, COMMANDER, MAYBEBOARD
    }

    private final CardLookup lookup = getCardLookup();
    private Section section = Section.MAIN;

    // commander copies still expected in the main deck: exports from MTGA list the commander in both sections
    private final Map<String, Integer> commandersToSkip = new HashMap<>();

    @Override
    protected void readLine(String line, DeckCardLists deckList, FixedInfo fixedInfo) {

        // moxfield support - remove foil status
        line = line.replace(" *F*", "");

        line = line.trim();
        String lowerLine = line.toLowerCase(Locale.ENGLISH);

        // mainboard to support decks from archidekt.com
        if (lowerLine.startsWith("deck") || lowerLine.startsWith("mainboard")) {
            section = Section.MAIN;
            return;
        }

        if (lowerLine.startsWith("commander")) {
            section = Section.COMMANDER;
            return;
        }

        // maybeboard cards are considered for the deck, but not part of it
        if (lowerLine.startsWith("maybeboard")) {
            section = Section.MAYBEBOARD;
            return;
        }

        if (lowerLine.startsWith("sideboard") || lowerLine.equals("")) {
            if (section != Section.MAYBEBOARD) {
                section = Section.SIDEBOARD;
            }
            return;
        }

        // archidekt.com marks: 1x amounts, *CMDR*, [Category] suffix
        CardLineMarks marks = CardLineMarks.read(line);
        if (marks.isExcluded() || section == Section.MAYBEBOARD) {
            return;
        }

        Matcher pattern = MTGA_PATTERN.matcher(CardNameUtil.normalizeCardName(marks.getLine()));

        if (!pattern.matches()) {
            sbMessage.append("Error reading '").append(line).append("'\n");
            return;
        }

        CardInfo found;
        int count = Integer.parseInt(pattern.group(1));
        String name = pattern.group(2);
        if (pattern.group(3) != null) {
            String setCode = pattern.group(3).toUpperCase(Locale.ENGLISH);
            String set = SET_REMAPPING.getOrDefault(setCode, setCode);
            String cardNumber = pattern.groupCount() >= 4 ? pattern.group(4) : null;
            found = lookup.lookupCardInfo(name, set, cardNumber);
        } else {
            found = lookup.lookupCardInfo(name, null, null);
        }

        if (found == null) {
            sbMessage.append("Could not find card for '").append(line).append("'\n");
            return;
        }

        DeckCardInfo.makeSureCardAmountFine(count, found.getName());

        boolean commander = section == Section.COMMANDER || marks.isCommander();
        if (commander) {
            // a commander is counted once, even if the list repeats it in the main deck
            int removed = removeFromMain(deckList, found.getName(), count);
            if (removed < count) {
                commandersToSkip.merge(found.getName(), count - removed, Integer::sum);
            }
        } else if (section == Section.MAIN && !marks.isSideboard()) {
            int skipped = Math.min(count, commandersToSkip.getOrDefault(found.getName(), 0));
            if (skipped > 0) {
                commandersToSkip.put(found.getName(), commandersToSkip.get(found.getName()) - skipped);
                count -= skipped;
            }
        }

        boolean sideboard = commander || marks.isSideboard() || section == Section.SIDEBOARD;
        List<DeckCardInfo> zone = sideboard ? deckList.getSideboard() : deckList.getCards();
        DeckCardInfo deckCardInfo = new DeckCardInfo(found.getName(), found.getCardNumber(), found.getSetCode());
        zone.addAll(Collections.nCopies(count, deckCardInfo.copy()));
    }

    private static int removeFromMain(DeckCardLists deckList, String cardName, int maxAmount) {
        int removed = 0;
        Iterator<DeckCardInfo> cards = deckList.getCards().iterator();
        while (removed < maxAmount && cards.hasNext()) {
            if (cardName.equals(cards.next().getCardName())) {
                cards.remove();
                removed++;
            }
        }
        return removed;
    }

    public static boolean isMTGA(String data) {
        // examples:
        // 4 Accumulated Knowledge (A25) 40
        // 4 Accumulated Knowledge
        // Deck
        // Commander
        // Mainboard - extra mark for archidekt.com
        // Sideboard - extra mark for archidekt.com
        // Maybeboard - extra mark for archidekt.com

        String firstLine = CardLineMarks.read(data.split("\\R", 2)[0]).getLine();
        String firstLineLower = firstLine.toLowerCase(Locale.ENGLISH);

        // by deck marks
        if (firstLineLower.startsWith("deck")
                || firstLineLower.startsWith("mainboard")
                || firstLineLower.startsWith("sideboard")
                || firstLineLower.startsWith("commander")
                || firstLineLower.startsWith("maybeboard")) {
            return true;
        }

        // by card marks
        Matcher pattern = MtgaImporter.MTGA_PATTERN.matcher(CardNameUtil.normalizeCardName(firstLine));
        return pattern.matches()
                && pattern.groupCount() >= 3
                && pattern.group(3) != null;
    }

}
