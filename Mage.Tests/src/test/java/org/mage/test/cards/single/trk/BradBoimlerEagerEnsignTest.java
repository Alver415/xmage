package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class BradBoimlerEagerEnsignTest extends CardTestPlayerBase {

    private static final String boimler = "Brad Boimler, Eager Ensign";

    @Test
    public void test_BecomesTapped_ExtraCounterUntilEndOfTurn() {
        // Whenever Brad Boimler becomes tapped, until end of turn, if one or more counters would be put on a
        // permanent you control, that many plus one of each of those kinds of counters are put on that permanent instead.
        addCard(Zone.BATTLEFIELD, playerA, boimler);
        addCard(Zone.BATTLEFIELD, playerA, "Forest");
        addCard(Zone.HAND, playerA, "Battlegrowth"); // {G} instant: put a +1/+1 counter on target creature

        attack(1, playerA, boimler);
        castSpell(1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Battlegrowth", boimler);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertLife(playerB, 20 - 2);
        assertCounterCount(playerA, boimler, CounterType.P1P1, 2);
    }

    @Test
    public void test_NotTapped_NormalCounters() {
        addCard(Zone.BATTLEFIELD, playerA, boimler);
        addCard(Zone.BATTLEFIELD, playerA, "Forest");
        addCard(Zone.HAND, playerA, "Battlegrowth");

        castSpell(1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Battlegrowth", boimler);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertCounterCount(playerA, boimler, CounterType.P1P1, 1);
    }
}
