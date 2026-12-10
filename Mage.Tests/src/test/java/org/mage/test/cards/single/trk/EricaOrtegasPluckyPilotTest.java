package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class EricaOrtegasPluckyPilotTest extends CardTestPlayerBase {

    private static final String erica = "Erica Ortegas, Plucky Pilot";

    @Test
    public void test_Tapped_PutLand_ReturnLandAtEndStep() {
        // Whenever Erica Ortegas becomes tapped, you may put a land card from your hand onto the battlefield.
        // If you do, return a land you control to its owner's hand at the beginning of the next end step.
        addCard(Zone.BATTLEFIELD, playerA, erica);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain");
        addCard(Zone.HAND, playerA, "Forest");

        attack(1, playerA, erica);
        setChoice(playerA, "Forest"); // put onto battlefield
        addTarget(playerA, "Mountain"); // return at end step

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertLife(playerB, 20 - 3);
        assertPermanentCount(playerA, "Forest", 1);
        assertHandCount(playerA, "Mountain", 1);
    }
}
