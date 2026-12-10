package org.mage.test.cards.single.msc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class HerculesOlympianHeroTest extends CardTestPlayerBase {

    private static final String hercules = "Hercules, Olympian Hero";

    @Test
    public void test_Attack_CounterAndIndestructible() {
        // Whenever Hercules attacks, put a +1/+1 counter on him. He gains indestructible until end of turn.
        addCard(Zone.BATTLEFIELD, playerA, hercules); // 3/3

        attack(1, playerA, hercules, playerB);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertCounterCount(playerA, hercules, CounterType.P1P1, 1);
        assertAbility(playerA, hercules, mage.abilities.keyword.IndestructibleAbility.getInstance(), true);
        assertLife(playerB, 20 - 4);
    }

    @Test
    public void test_DealtDamage_OnlyFirstTimeEachTurn() {
        // Whenever Hercules is dealt damage for the first time each turn, put that many +1/+1 counters on him.
        addCard(Zone.BATTLEFIELD, playerA, hercules); // 3/3
        addCard(Zone.HAND, playerA, "Shock", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 2);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Shock", hercules);
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Shock", hercules);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertCounterCount(playerA, hercules, CounterType.P1P1, 2);
        assertPermanentCount(playerA, hercules, 1);
    }
}
