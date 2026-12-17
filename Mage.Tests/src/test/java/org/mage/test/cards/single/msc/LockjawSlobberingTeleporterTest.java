package org.mage.test.cards.single.msc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class LockjawSlobberingTeleporterTest extends CardTestPlayerBase {

    private static final String lockjaw = "Lockjaw, Slobbering Teleporter";

    @Test
    public void test_NoncreatureSpellCast_CounterAndUnblockable() {
        // At the beginning of combat on your turn, if you've cast a noncreature spell this turn, put a +1/+1 counter
        // on Lockjaw. When you do, Lockjaw and up to one other target creature you control can't be blocked this turn.
        addCard(Zone.BATTLEFIELD, playerA, lockjaw); // 1/1
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears"); // 2/2
        addCard(Zone.HAND, playerA, "Shock");
        addCard(Zone.BATTLEFIELD, playerA, "Mountain");
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Shock", playerB);
        addTarget(playerA, "Grizzly Bears"); // reflexive trigger

        attack(1, playerA, lockjaw, playerB);
        attack(1, playerA, "Grizzly Bears", playerB);
        block(1, playerB, "Hill Giant", "Grizzly Bears"); // not allowed

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertCounterCount(playerA, lockjaw, CounterType.P1P1, 1);
        assertLife(playerB, 20 - 2 - 2 - 2);
    }

    @Test
    public void test_NoNoncreatureSpell_NoTrigger() {
        addCard(Zone.BATTLEFIELD, playerA, lockjaw);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertCounterCount(playerA, lockjaw, CounterType.P1P1, 0);
    }
}
