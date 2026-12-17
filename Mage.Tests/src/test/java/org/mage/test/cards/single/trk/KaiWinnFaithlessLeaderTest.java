package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class KaiWinnFaithlessLeaderTest extends CardTestPlayerBase {

    private static final String kai = "Kai Winn, Faithless Leader";

    @Test
    public void test_OpponentCastsChosenName_LosesLife() {
        // As Kai Winn enters, choose a nonland card name.
        // Whenever an opponent casts a spell with the chosen name or activates an ability of a source with the chosen name, that player loses 3 life.
        addCard(Zone.HAND, playerA, kai);
        addCard(Zone.BATTLEFIELD, playerA, "Swamp", 2);
        addCard(Zone.HAND, playerB, "Lightning Bolt");
        addCard(Zone.BATTLEFIELD, playerB, "Mountain");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, kai);
        setChoice(playerA, "Lightning Bolt");

        castSpell(2, PhaseStep.PRECOMBAT_MAIN, playerB, "Lightning Bolt", playerA);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.END_TURN);
        execute();

        assertLife(playerA, 20 - 3);
        assertLife(playerB, 20 - 3);
    }

    @Test
    public void test_OpponentActivatesChosenName_LosesLife() {
        addCard(Zone.HAND, playerA, kai);
        addCard(Zone.BATTLEFIELD, playerA, "Swamp", 2);
        addCard(Zone.BATTLEFIELD, playerB, "Gemstone Array"); // {2}: Put a charge counter on this artifact.
        addCard(Zone.BATTLEFIELD, playerB, "Mountain", 2);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, kai);
        setChoice(playerA, "Gemstone Array");

        activateAbility(2, PhaseStep.PRECOMBAT_MAIN, playerB, "{2}: Put a charge counter");

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.END_TURN);
        execute();

        assertLife(playerB, 20 - 3);
    }
}
