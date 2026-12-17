package org.mage.test.cards.single.hob;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class SilvanRevelerTest extends CardTestPlayerBase {

    private static final String reveler = "Silvan Reveler";

    @Test
    public void test_Etb_DiscardLand_PutsItOntoBattlefieldTapped() {
        // When this creature enters, draw a card, then discard a card. If you discard a land card this way,
        // put it from your graveyard onto the battlefield tapped.
        addCard(Zone.HAND, playerA, reveler);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);
        addCard(Zone.LIBRARY, playerA, "Mountain");
        addCard(Zone.HAND, playerA, "Lightning Bolt"); // keep the discard a real choice

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, reveler);
        setChoice(playerA, "Mountain"); // discard

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, reveler, 1);
        assertPermanentCount(playerA, "Mountain", 1);
        assertTapped("Mountain", true);
    }

    @Test
    public void test_Etb_DiscardNonland_StaysInGraveyard() {
        addCard(Zone.HAND, playerA, reveler);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);
        addCard(Zone.HAND, playerA, "Lightning Bolt");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, reveler);
        setChoice(playerA, "Lightning Bolt"); // discard

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, "Lightning Bolt", 1);
    }

    @Test
    public void test_Landfall_PayToReturnFromGraveyard() {
        // Landfall -- Whenever a land you control enters, you may pay {1}{G}{U}. If you do, return this card
        // from your graveyard to your hand.
        addCard(Zone.GRAVEYARD, playerA, reveler);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 1);
        addCard(Zone.HAND, playerA, "Plains");

        playLand(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Plains");
        setChoice(playerA, true); // pay {1}{G}{U}

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertHandCount(playerA, reveler, 1);
        assertGraveyardCount(playerA, reveler, 0);
    }
}
