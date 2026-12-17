package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class QYourIllustriousHostTest extends CardTestPlayerBase {

    @Test
    public void test_TapFaeriesExileAndCastForFree() {
        // Tap three untapped Faeries you control: Exile cards from the top of your library until you exile a nonland card.
        // You may cast that card without paying its mana cost.
        addCard(Zone.BATTLEFIELD, playerA, "Q, Your Illustrious Host");
        addCard(Zone.BATTLEFIELD, playerA, "Cloud Sprite", 3); // Faerie 1/1

        skipInitShuffling();
        removeAllCardsFromLibrary(playerA);
        addCard(Zone.LIBRARY, playerA, "Lightning Bolt");
        addCard(Zone.LIBRARY, playerA, "Mountain"); // top

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Tap three untapped Faeries");
        setChoice(playerA, "Cloud Sprite", 3); // tap cost
        setChoice(playerA, true); // cast Lightning Bolt for free
        addTarget(playerA, playerB);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertTappedCount("Cloud Sprite", true, 3);
        assertExileCount(playerA, "Mountain", 1);
        assertGraveyardCount(playerA, "Lightning Bolt", 1);
        assertLife(playerB, 20 - 3);
    }
}
