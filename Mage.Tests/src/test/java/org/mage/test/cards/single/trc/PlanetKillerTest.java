package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class PlanetKillerTest extends CardTestPlayerBase {

    private static final String killer = "Planet Killer";

    @Test
    public void test_CombatDamage_CounterPerDefenderLand() {
        // Whenever this creature deals combat damage to a player, put a +1/+1 counter on it for each land that
        // player controls.
        addCard(Zone.BATTLEFIELD, playerA, killer);
        addCard(Zone.BATTLEFIELD, playerA, "Wastes", 2);
        addCard(Zone.BATTLEFIELD, playerB, "Island", 3);

        // attacks each combat if able, so it is declared as an attacker automatically

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_COMBAT);
        execute();

        assertLife(playerB, 20 - 9);
        assertCounterCount(playerA, killer, CounterType.P1P1, 3);
    }
}
