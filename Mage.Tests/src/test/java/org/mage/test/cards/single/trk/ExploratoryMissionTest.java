package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class ExploratoryMissionTest extends CardTestPlayerBase {

    private static final String mission = "Exploratory Mission";

    @Test
    public void test_Landfall_ExileUntilNonland_MayPlay() {
        // Landfall -- Whenever a land you control enters, put a quest counter on this enchantment. Then exile cards
        // from the top of your library until you exile a nonland card. You may play that card this turn.
        skipInitShuffling();
        removeAllCardsFromLibrary(playerA);
        addCard(Zone.LIBRARY, playerA, "Lightning Bolt");
        addCard(Zone.LIBRARY, playerA, "Island"); // top

        addCard(Zone.BATTLEFIELD, playerA, mission);
        addCard(Zone.HAND, playerA, "Mountain");

        playLand(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Mountain");
        castSpell(1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Lightning Bolt", playerB);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertCounterCount(mission, CounterType.QUEST, 1);
        assertExileCount(playerA, "Island", 1);
        assertGraveyardCount(playerA, "Lightning Bolt", 1);
        assertLife(playerB, 20 - 3);
    }
}
