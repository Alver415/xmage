package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class LieutenantNyotaUhuraTest extends CardTestPlayerBase {

    private static final String uhura = "Lieutenant Nyota Uhura";

    @Test
    public void test_ExileTopX_CastInstantFree_RestToBottom() {
        // Strange new worlds -- {4}, {T}: Target opponent exiles the top X cards of their library, where X is the
        // number of differently named lands you control. You may cast an instant or sorcery spell from among them
        // without paying its mana cost. Then that player puts the rest on the bottom of their library in a random order.
        addCard(Zone.BATTLEFIELD, playerA, uhura);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 1);
        addCard(Zone.BATTLEFIELD, playerA, "Swamp", 1); // 3 differently named lands
        addCard(Zone.LIBRARY, playerB, "Lightning Bolt");
        addCard(Zone.LIBRARY, playerB, "Grizzly Bears");
        addCard(Zone.LIBRARY, playerB, "Mountain");
        skipInitShuffling();

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "<i>Strange new worlds", playerB);
        setChoice(playerA, true); // cast Lightning Bolt for free
        addTarget(playerA, playerB); // bolt target

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertLife(playerB, 20 - 3);
        assertGraveyardCount(playerB, "Lightning Bolt", 1);
        assertExileCount(playerB, 0);
        assertTapped(uhura, true);
    }
}
