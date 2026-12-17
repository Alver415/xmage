package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class EnsignHarryKimOperationsTest extends CardTestPlayerBase {

    private static final String kim = "Ensign Harry Kim, Operations";

    @Test
    public void test_GreaterPowerEnters_GetsCounter() {
        // Whenever another creature you control enters, if it has greater power than Ensign Kim, put a +1/+1 counter on Ensign Kim.
        addCard(Zone.BATTLEFIELD, playerA, kim);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 4);
        addCard(Zone.HAND, playerA, "Grizzly Bears"); // 2/2
        addCard(Zone.HAND, playerA, "Llanowar Elves"); // 1/1

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Grizzly Bears");
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Llanowar Elves");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertCounterCount(playerA, kim, CounterType.P1P1, 1);
        assertPowerToughness(playerA, kim, 2, 3);
    }

    @Test
    public void test_RemoveCountersFromAmong_DrawCard() {
        // {2}, Remove two +1/+1 counters from among creatures you control: Draw a card.
        addCard(Zone.BATTLEFIELD, playerA, kim);
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 2);

        addCounters(1, PhaseStep.UPKEEP, playerA, kim, CounterType.P1P1, 1);
        addCounters(1, PhaseStep.UPKEEP, playerA, "Grizzly Bears", CounterType.P1P1, 1);

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{2}, Remove");
        setChoice(playerA, kim + "^Grizzly Bears"); // one counter from each

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertCounterCount(playerA, kim, CounterType.P1P1, 0);
        assertCounterCount(playerA, "Grizzly Bears", CounterType.P1P1, 0);
        assertHandCount(playerA, 1);
    }
}
