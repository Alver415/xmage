package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class ThoseOldScientistsTest extends CardTestPlayerBase {

    private static final String saga = "Those Old Scientists";

    @Test
    public void test_LootThenReturnInstant() {
        // I -- Draw two cards, then discard two cards.
        // II -- Return up to one target artifact, instant, or sorcery card from your graveyard to your hand.
        skipInitShuffling();
        addCard(Zone.HAND, playerA, saga);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 3);
        addCard(Zone.GRAVEYARD, playerA, "Lightning Bolt");
        addCard(Zone.LIBRARY, playerA, "Swamp", 2);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, saga);
        // chapter I: hand is exactly the two drawn Swamps, so both are discarded without a choice

        addTarget(playerA, "Lightning Bolt"); // chapter II

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.PRECOMBAT_MAIN);
        execute();

        assertGraveyardCount(playerA, "Swamp", 2);
        assertHandCount(playerA, "Lightning Bolt", 1);
    }
}
