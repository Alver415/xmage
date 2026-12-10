package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class USSEnterpriseCTimeTossedTest extends CardTestPlayerBase {

    private static final String enterprise = "U.S.S. Enterprise-C, Time-Tossed";

    @Test
    public void test_Enters_DiscardHandDrawThatMany() {
        // When U.S.S. Enterprise-C enters or dies, you may discard your hand. If you do, draw a card for each
        // card discarded this way.
        addCard(Zone.HAND, playerA, enterprise);
        addCard(Zone.BATTLEFIELD, playerA, "Wastes", 5);
        addCard(Zone.HAND, playerA, "Lightning Bolt");
        addCard(Zone.HAND, playerA, "Shock");
        addCard(Zone.HAND, playerA, "Grizzly Bears");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, enterprise);
        setChoice(playerA, true); // discard hand

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, "Lightning Bolt", 1);
        assertGraveyardCount(playerA, "Shock", 1);
        assertGraveyardCount(playerA, "Grizzly Bears", 1);
        assertHandCount(playerA, 3);
    }

    @Test
    public void test_Dies_AsCreature() {
        addCard(Zone.BATTLEFIELD, playerA, enterprise);
        addCard(Zone.HAND, playerA, "Lightning Bolt");
        addCard(Zone.HAND, playerB, "Murder");
        addCard(Zone.BATTLEFIELD, playerB, "Swamp", 3);

        addCounters(1, PhaseStep.UPKEEP, playerA, enterprise, CounterType.CHARGE, 3);
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerB, "Murder", enterprise);
        setChoice(playerA, true); // discard hand

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, enterprise, 1);
        assertGraveyardCount(playerA, "Lightning Bolt", 1);
        assertHandCount(playerA, 1);
    }
}
