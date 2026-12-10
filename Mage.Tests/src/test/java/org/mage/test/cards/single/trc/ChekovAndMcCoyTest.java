package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class ChekovAndMcCoyTest extends CardTestPlayerBase {

    private static final String chekov = "Chekov and McCoy";

    @Test
    public void test_PutCounters_DrawThatManyOnlyOnceEachTurn() {
        // Whenever you put one or more +1/+1 counters on Chekov and McCoy, you may draw that many cards.
        // Do this only once each turn.
        addCard(Zone.BATTLEFIELD, playerA, chekov);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 2);
        addCard(Zone.HAND, playerA, "Battlegrowth", 2); // {G} instant: put a +1/+1 counter on target creature

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Battlegrowth", chekov);
        setChoice(playerA, true); // draw
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Battlegrowth", chekov);
        // already used this turn - no more prompt

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertCounterCount(playerA, chekov, CounterType.P1P1, 2);
        assertHandCount(playerA, 1);
    }
}
