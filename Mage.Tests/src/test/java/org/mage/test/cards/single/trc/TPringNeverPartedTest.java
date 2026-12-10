package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class TPringNeverPartedTest extends CardTestPlayerBase {

    private static final String tpring = "T'Pring, Never Parted";

    @Test
    public void test_Fight_DrawForEachFighterThatDies() {
        // Kal-if-fee -- When T'Pring enters, choose another target creature you control and target creature an
        // opponent controls. You may have the chosen creatures fight each other. Whenever a creature that fought
        // this way dies this turn, you draw a card.
        addCard(Zone.HAND, playerA, tpring);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 3);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerA, "Llanowar Elves");
        addCard(Zone.BATTLEFIELD, playerB, "Ashcoat Bear"); // 2/2
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, tpring);
        addTarget(playerA, "Grizzly Bears");
        addTarget(playerA, "Ashcoat Bear");
        setChoice(playerA, true); // fight
        setChoice(playerA, "Whenever a creature that fought this way dies"); // order of two identical triggers

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, "Grizzly Bears", 1);
        assertGraveyardCount(playerB, "Ashcoat Bear", 1);
        assertHandCount(playerA, 2);
    }
}
