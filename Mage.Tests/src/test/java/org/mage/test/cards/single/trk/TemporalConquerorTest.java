package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class TemporalConquerorTest extends CardTestPlayerBase {

    private static final String conqueror = "Temporal Conqueror";

    @Test
    public void test_Etb_NoLand_CreateTreasure() {
        // When this creature enters, mill three cards. Then return a land card from your graveyard to your hand.
        // If you can't, create a Treasure token.
        skipInitShuffling();
        removeAllCardsFromLibrary(playerA);
        addCard(Zone.LIBRARY, playerA, "Grizzly Bears");
        addCard(Zone.LIBRARY, playerA, "Lightning Bolt");
        addCard(Zone.LIBRARY, playerA, "Shock");
        addCard(Zone.HAND, playerA, conqueror);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 3);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, conqueror);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, 3);
        assertPermanentCount(playerA, "Treasure Token", 1);
    }

    @Test
    public void test_Etb_ReturnLand() {
        skipInitShuffling();
        removeAllCardsFromLibrary(playerA);
        addCard(Zone.LIBRARY, playerA, "Grizzly Bears");
        addCard(Zone.LIBRARY, playerA, "Island");
        addCard(Zone.LIBRARY, playerA, "Shock");
        addCard(Zone.HAND, playerA, conqueror);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 3);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, conqueror);
        setChoice(playerA, "Island");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertHandCount(playerA, "Island", 1);
        assertGraveyardCount(playerA, 2);
        assertPermanentCount(playerA, "Treasure Token", 0);
    }
}
