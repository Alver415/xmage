package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class WillRikerFirstInTheFieldTest extends CardTestPlayerBase {

    private static final String riker = "Will Riker, First in the Field";

    @Test
    public void test_BeginningOfCombat_LandsEnterThenSacrificed() {
        // At the beginning of combat on your turn, reveal cards from the top of your library until you reveal two
        // land cards. Put those land cards onto the battlefield and the rest on the bottom of your library in a
        // random order. Sacrifice those lands at the beginning of your next end step.
        skipInitShuffling();
        removeAllCardsFromLibrary(playerA);
        addCard(Zone.LIBRARY, playerA, "Island");
        addCard(Zone.LIBRARY, playerA, "Lightning Bolt");
        addCard(Zone.LIBRARY, playerA, "Forest");
        addCard(Zone.LIBRARY, playerA, "Grizzly Bears"); // top
        addCard(Zone.BATTLEFIELD, playerA, riker);

        checkPermanentCount("forest", 1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Forest", 1);
        checkPermanentCount("island", 1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Island", 1);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertPermanentCount(playerA, "Forest", 0);
        assertPermanentCount(playerA, "Island", 0);
        assertGraveyardCount(playerA, "Forest", 1);
        assertGraveyardCount(playerA, "Island", 1);
        assertLibraryCount(playerA, 2);
    }
}
