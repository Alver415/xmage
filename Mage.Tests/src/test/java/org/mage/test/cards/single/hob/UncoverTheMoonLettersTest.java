package org.mage.test.cards.single.hob;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class UncoverTheMoonLettersTest extends CardTestPlayerBase {

    private static final String uncover = "Uncover the Moon-Letters";

    @Test
    public void test_CastNoncreature_DrawManaSpent_DiscardTwo() {
        // Whenever you cast a noncreature spell, you may draw X cards, where X is the amount of mana spent to cast
        // that spell. If you do, discard two cards.
        removeAllCardsFromLibrary(playerA);
        addCard(Zone.LIBRARY, playerA, "Mountain", 10);
        addCard(Zone.BATTLEFIELD, playerA, uncover);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 3);
        addCard(Zone.HAND, playerA, "Divination"); // {2}{U}: draw two cards
        addCard(Zone.HAND, playerA, "Lightning Bolt");
        addCard(Zone.HAND, playerA, "Shock");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Divination");
        setChoice(playerA, true); // draw X
        setChoice(playerA, "Lightning Bolt^Shock"); // discard two

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertHandCount(playerA, "Mountain", 3 + 2);
        assertHandCount(playerA, 5);
        assertGraveyardCount(playerA, "Lightning Bolt", 1);
        assertGraveyardCount(playerA, "Shock", 1);
        assertGraveyardCount(playerA, "Divination", 1);
    }

    @Test
    public void test_CreatureSpell_NoTrigger() {
        addCard(Zone.BATTLEFIELD, playerA, uncover);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 2);
        addCard(Zone.HAND, playerA, "Grizzly Bears");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertHandCount(playerA, 0);
    }
}
