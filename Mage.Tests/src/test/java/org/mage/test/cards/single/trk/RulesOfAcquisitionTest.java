package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class RulesOfAcquisitionTest extends CardTestPlayerBase {

    private static final String rules = "Rules of Acquisition";

    @Test
    public void test_Mode1_StealAndOpponentDraws() {
        // Follow the 3rd Rule -- Gain control of target nonland permanent an opponent controls. That opponent draws three cards.
        addCard(Zone.HAND, playerA, rules);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 5);
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, rules, "Grizzly Bears");
        setModeChoice(playerA, "1");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertHandCount(playerB, 3);
        assertHandCount(playerA, 0);
    }

    @Test
    public void test_Mode2_GiveAwayAndDraw() {
        // Follow the 98th Rule -- Target opponent gains control of target nonland permanent you control. If they do, you draw three cards.
        addCard(Zone.HAND, playerA, rules);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 5);
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, rules);
        setModeChoice(playerA, "2");
        addTarget(playerA, playerB);
        addTarget(playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerB, "Grizzly Bears", 1);
        assertHandCount(playerA, 3);
    }
}
