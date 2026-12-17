package org.mage.test.cards.single.msc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class WhirlwindKillerCycloneTest extends CardTestPlayerBase {

    private static final String whirlwind = "Whirlwind, Killer Cyclone";

    @Test
    public void test_EnteredThisTurnAttacks_TargetCantBlock() {
        // Haste
        // Whenever one or more creatures you control that entered this turn attack a player, target creature that
        // player controls can't block this turn.
        addCard(Zone.HAND, playerA, whirlwind); // 2/3
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 3);
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, whirlwind);
        attack(1, playerA, whirlwind, playerB);
        addTarget(playerA, "Hill Giant");
        block(1, playerB, "Hill Giant", whirlwind); // not allowed

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertLife(playerB, 20 - 2);
        assertPermanentCount(playerA, whirlwind, 1);
    }
}
