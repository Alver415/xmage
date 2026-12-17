package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class KesEvolvingTelepathTest extends CardTestPlayerBase {

    private static final String kes = "Kes, Evolving Telepath";

    @Test
    public void test_EndStep_AddCounterAndDraw() {
        // At the beginning of your end step, put a time counter on Kes, then draw X cards, where X is the number
        // of time counters on her. Then if she has nine or more time counters on her, sacrifice her.
        addCard(Zone.BATTLEFIELD, playerA, kes);
        addCounters(1, PhaseStep.UPKEEP, playerA, kes, CounterType.TIME, 2);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.CLEANUP);
        execute();

        assertCounterCount(playerA, kes, CounterType.TIME, 3);
        assertHandCount(playerA, 3);
    }

    @Test
    public void test_EndStep_NineCounters_Sacrifice() {
        removeAllCardsFromLibrary(playerA);
        addCard(Zone.LIBRARY, playerA, "Island", 9);
        addCard(Zone.BATTLEFIELD, playerA, kes);
        addCounters(1, PhaseStep.UPKEEP, playerA, kes, CounterType.TIME, 8);
        setChoice(playerA, "Island^Island"); // cleanup discard down to seven

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.CLEANUP);
        execute();

        assertGraveyardCount(playerA, kes, 1);
        assertHandCount(playerA, 7); // drew nine
    }
}
