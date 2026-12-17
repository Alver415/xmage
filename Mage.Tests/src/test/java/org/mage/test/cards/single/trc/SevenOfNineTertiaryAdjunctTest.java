package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class SevenOfNineTertiaryAdjunctTest extends CardTestPlayerBase {

    private static final String seven = "Seven of Nine, Tertiary Adjunct";

    @Test
    public void test_DiscardNonland_ChargeCountersOnArtifact() {
        // That Is Irrelevant -- {T}: Draw a card, then discard a card. When you discard a nonland card this way,
        // put two charge counters on up to one target artifact.
        addCard(Zone.BATTLEFIELD, playerA, seven);
        addCard(Zone.BATTLEFIELD, playerA, "Mind Stone");
        addCard(Zone.HAND, playerA, "Lightning Bolt");
        addCard(Zone.HAND, playerA, "Mountain");

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "<i>That Is Irrelevant");
        setChoice(playerA, "Lightning Bolt"); // discard
        addTarget(playerA, "Mind Stone");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, "Lightning Bolt", 1);
        assertCounterCount(playerA, "Mind Stone", CounterType.CHARGE, 2);
    }

    @Test
    public void test_DiscardLand_NoTrigger() {
        addCard(Zone.BATTLEFIELD, playerA, seven);
        addCard(Zone.BATTLEFIELD, playerA, "Mind Stone");
        addCard(Zone.HAND, playerA, "Lightning Bolt");
        addCard(Zone.HAND, playerA, "Mountain");

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "<i>That Is Irrelevant");
        setChoice(playerA, "Mountain"); // discard

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, "Mountain", 1);
        assertCounterCount(playerA, "Mind Stone", CounterType.CHARGE, 0);
    }
}
