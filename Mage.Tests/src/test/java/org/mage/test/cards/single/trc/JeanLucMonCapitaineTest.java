package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class JeanLucMonCapitaineTest extends CardTestPlayerBase {

    @Test
    public void test_FaeriesEnterWithCounters() {
        // Federation -- Faeries you control enter with an additional +1/+1 counter on them
        // for each creature type among non-Borg creatures you already control.
        addCard(Zone.BATTLEFIELD, playerA, "Jean-Luc, Mon Capitaine"); // Human Officer
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears"); // Bear
        addCard(Zone.BATTLEFIELD, playerA, "Island", 3);
        addCard(Zone.HAND, playerA, "Cloud Sprite"); // {U} Faerie 1/1
        addCard(Zone.HAND, playerA, "Coral Merfolk"); // {1}{U} Merfolk 2/1, not a Faerie

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Cloud Sprite");
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Coral Merfolk");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        // Human, Officer, Bear = 3 creature types
        assertCounterCount(playerA, "Cloud Sprite", CounterType.P1P1, 3);
        assertPowerToughness(playerA, "Cloud Sprite", 4, 4);
        assertCounterCount(playerA, "Coral Merfolk", CounterType.P1P1, 0);
    }
}
