package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestCommanderDuelBase;

/**
 * @author Claude
 */
public class JaniceRandEssentialAideTest extends CardTestCommanderDuelBase {

    private static final String janice = "Janice Rand, Essential Aide";

    @Test
    public void test_CommanderEnters_CounterAndRevealUntilLand() {
        // Whenever a commander you control enters or attacks, put a +1/+1 counter on it, then reveal cards from the
        // top of your library until you reveal a land card. Put that card onto the battlefield tapped and the rest on
        // the bottom of your library in a random order.
        addCard(Zone.BATTLEFIELD, playerA, janice);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 2);
        addCard(Zone.COMMAND, playerA, "Grizzly Bears");
        addCard(Zone.LIBRARY, playerA, "Wastes");
        addCard(Zone.LIBRARY, playerA, "Lightning Bolt");
        skipInitShuffling();

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertCounterCount(playerA, "Grizzly Bears", CounterType.P1P1, 1);
        assertPermanentCount(playerA, "Wastes", 1);
        assertTapped("Wastes", true);
        assertHandCount(playerA, "Lightning Bolt", 0);
        assertGraveyardCount(playerA, "Lightning Bolt", 0);
    }
}
