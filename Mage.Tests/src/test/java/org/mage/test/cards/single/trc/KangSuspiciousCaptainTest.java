package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import mage.game.permanent.Permanent;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class KangSuspiciousCaptainTest extends CardTestPlayerBase {

    private static final String kang = "Kang, Suspicious Captain";

    @Test
    public void test_GoadBoth_GoadedAttackGivesCounter() {
        // When Kang enters, choose target creature an opponent controls. Kang and that creature are goaded for as
        // long as you control Kang.
        // Whenever one or more goaded creatures attack, put a +1/+1 counter on target creature you control.
        addCard(Zone.HAND, playerA, kang);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 4);
        addCard(Zone.BATTLEFIELD, playerA, "Llanowar Elves");
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, kang);
        addTarget(playerA, "Grizzly Bears");

        // turn 2: goaded Grizzly Bears is forced to attack
        addTarget(playerA, "Llanowar Elves"); // +1/+1 counter

        // turn 3: goaded Kang is forced to attack
        addTarget(playerA, "Llanowar Elves"); // +1/+1 counter

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        Permanent bears = getPermanent("Grizzly Bears", playerB);
        Assert.assertFalse("Grizzly Bears must be goaded", bears.getGoadingPlayers().isEmpty());
        Assert.assertFalse("Kang must be goaded", getPermanent(kang, playerA).getGoadingPlayers().isEmpty());
        Assert.assertTrue("Hill Giant must not be goaded", getPermanent("Hill Giant", playerB).getGoadingPlayers().isEmpty());
        assertCounterCount(playerA, "Llanowar Elves", CounterType.P1P1, 2);
        assertLife(playerA, 20 - 2);
        assertLife(playerB, 20 - 4);
    }
}
