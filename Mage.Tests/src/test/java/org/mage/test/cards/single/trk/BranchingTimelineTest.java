package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class BranchingTimelineTest extends CardTestPlayerBase {

    @Test
    public void test_RevealX_PutPermanentsOntoBattlefieldTapped() {
        // Strange new worlds -- Reveal the top X cards of your library, where X is the number of differently named
        // lands you control. Put all permanent cards revealed this way onto the battlefield tapped and the rest on
        // the bottom of your library in a random order.
        skipInitShuffling();
        removeAllCardsFromLibrary(playerA);
        addCard(Zone.LIBRARY, playerA, "Shock");
        addCard(Zone.LIBRARY, playerA, "Forest");
        addCard(Zone.LIBRARY, playerA, "Sol Ring");
        addCard(Zone.LIBRARY, playerA, "Lightning Bolt");
        addCard(Zone.LIBRARY, playerA, "Grizzly Bears"); // top
        addCard(Zone.HAND, playerA, "Branching Timeline");
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 4);
        addCard(Zone.BATTLEFIELD, playerA, "Island");
        addCard(Zone.BATTLEFIELD, playerA, "Mountain");
        addCard(Zone.BATTLEFIELD, playerA, "Plains");
        addCard(Zone.BATTLEFIELD, playerA, "Swamp"); // 5 differently named lands

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Branching Timeline");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertTapped("Grizzly Bears", true);
        assertPermanentCount(playerA, "Sol Ring", 1);
        assertPermanentCount(playerA, "Forest", 5);
        assertLibraryCount(playerA, 2);
    }
}
