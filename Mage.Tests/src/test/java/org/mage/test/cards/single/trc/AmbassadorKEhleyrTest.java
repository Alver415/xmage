package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class AmbassadorKEhleyrTest extends CardTestPlayerBase {

    private static final String kehleyr = "Ambassador K'Ehleyr";

    @Test
    public void test_Parley_CountersForNonlandAndEachPlayerDraws() {
        // Parley -- At the beginning of combat on your turn, each player reveals the top card of their library,
        // then draws a card. For each nonland card revealed this way, put a +1/+1 counter on Ambassador K'Ehleyr.
        addCard(Zone.BATTLEFIELD, playerA, kehleyr);
        addCard(Zone.LIBRARY, playerA, "Grizzly Bears");
        addCard(Zone.LIBRARY, playerB, "Lightning Bolt");
        skipInitShuffling();

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.DECLARE_ATTACKERS);
        execute();

        assertCounterCount(playerA, kehleyr, CounterType.P1P1, 2);
        assertPowerToughness(playerA, kehleyr, 4, 4);
        assertHandCount(playerA, "Grizzly Bears", 1);
        assertHandCount(playerB, "Lightning Bolt", 1);
    }

    @Test
    public void test_Parley_LandsGiveNoCounters() {
        addCard(Zone.BATTLEFIELD, playerA, kehleyr);
        addCard(Zone.LIBRARY, playerA, "Plains");
        addCard(Zone.LIBRARY, playerB, "Island");
        skipInitShuffling();

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.DECLARE_ATTACKERS);
        execute();

        assertPowerToughness(playerA, kehleyr, 2, 2);
        assertHandCount(playerA, "Plains", 1);
        assertHandCount(playerB, "Island", 1);
    }
}
