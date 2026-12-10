package org.mage.test.cards.single.hob;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class RhovanionRampagerTest extends CardTestPlayerBase {

    private static final String rampager = "Rhovanion Rampager"; // 3/2
    private static final String army = "Goblin Army Token";

    @Test
    public void test_Attack_SacrificeAnother_GetsCountersEqualToPower() {
        // Whenever this creature attacks, you may sacrifice another creature. If you do, put a number of
        // +1/+1 counters on this creature equal to the sacrificed creature's power.
        addCard(Zone.BATTLEFIELD, playerA, rampager);
        addCard(Zone.BATTLEFIELD, playerA, "Hill Giant"); // 3/3

        attack(1, playerA, rampager, playerB);
        setChoice(playerA, "Hill Giant"); // sacrifice

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, "Hill Giant", 1);
        assertPowerToughness(playerA, rampager, 6, 5);
        assertLife(playerB, 20 - 6);
    }

    @Test
    public void test_Dies_AmassGoblinsEqualToPower() {
        // When this creature dies, amass Goblins X, where X is this creature's power.
        addCard(Zone.BATTLEFIELD, playerA, rampager);
        addCard(Zone.BATTLEFIELD, playerB, "Mountain");
        addCard(Zone.HAND, playerB, "Lightning Bolt");

        castSpell(2, PhaseStep.PRECOMBAT_MAIN, playerB, "Lightning Bolt", rampager);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, rampager, 1);
        assertPermanentCount(playerA, army, 1);
        assertPowerToughness(playerA, army, 3, 3);
    }
}
