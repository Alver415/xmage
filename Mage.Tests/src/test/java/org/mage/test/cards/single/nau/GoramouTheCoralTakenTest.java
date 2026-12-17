package org.mage.test.cards.single.nau;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class GoramouTheCoralTakenTest extends CardTestPlayerBase {

    private static final String goramou = "Goramou the Coral-Taken";

    @Test
    public void test_Etb_CreatesBlood() {
        addCard(Zone.HAND, playerA, goramou);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 1);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 2);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, goramou);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, goramou, 1);
        assertPermanentCount(playerA, "Blood Token", 1);
    }

    @Test
    public void test_DiscardLands_ExileOne_PutOntoBattlefieldAtEndStep() {
        // Whenever you discard one or more land cards, you may exile one of them from your graveyard. If you do,
        // put that card onto the battlefield tapped at the beginning of the next end step.
        removeAllCardsFromLibrary(playerA);
        addCard(Zone.LIBRARY, playerA, "Island", 5);
        addCard(Zone.BATTLEFIELD, playerA, goramou);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain");
        addCard(Zone.HAND, playerA, "Faithless Looting"); // {R}: draw two cards, then discard two cards
        addCard(Zone.HAND, playerA, "Forest");
        addCard(Zone.HAND, playerA, "Plains");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Faithless Looting");
        setChoice(playerA, "Forest^Plains"); // discard
        setChoice(playerA, true); // exile one of them
        setChoice(playerA, "Forest");

        checkExileCount("exiled until end step", 1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Forest", 1);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertPermanentCount(playerA, "Forest", 1);
        assertTapped("Forest", true);
        assertGraveyardCount(playerA, "Plains", 1);
    }
}
