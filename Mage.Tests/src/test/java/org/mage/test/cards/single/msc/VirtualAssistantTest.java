package org.mage.test.cards.single.msc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.mage.test.player.TestPlayer;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class VirtualAssistantTest extends CardTestPlayerBase {

    private static final String assistant = "Virtual Assistant";
    private static final String goNuts = "Go Nuts!";
    private static final String lion = "Silvercoat Lion";
    private static final String bear = "Grizzly Bears";
    private static final String vanguard = "Elite Vanguard";

    @Test
    public void test_CastUsingTeamwork_CreatesRobot() {
        // Whenever you cast a spell using teamwork, create a 1/1 colorless Robot Hero artifact creature token with flying.
        addCard(Zone.BATTLEFIELD, playerA, assistant);
        addCard(Zone.HAND, playerA, goNuts);
        addCard(Zone.BATTLEFIELD, playerA, "Forest");
        addCard(Zone.BATTLEFIELD, playerA, lion);
        addCard(Zone.BATTLEFIELD, playerA, bear);
        addCard(Zone.BATTLEFIELD, playerB, vanguard);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, goNuts);
        setChoice(playerA, true); // Pay Teamwork 3
        setModeChoice(playerA, "1");
        setModeChoice(playerA, "2");
        addTarget(playerA, lion); // +1/+1 counter mode
        addTarget(playerA, lion); // fight mode, creature you control
        addTarget(playerA, vanguard); // fight mode, creature an opponent controls
        setChoice(playerA, lion + "^" + bear); // Teamwork creatures, total power 4
        setChoice(playerA, TestPlayer.CHOICE_SKIP); // Stop selecting teamwork creatures

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();

        assertPermanentCount(playerA, "Robot Hero Token", 1);
    }

    @Test
    public void test_CastWithoutTeamwork_NoRobot() {
        addCard(Zone.BATTLEFIELD, playerA, assistant);
        addCard(Zone.HAND, playerA, goNuts);
        addCard(Zone.BATTLEFIELD, playerA, "Forest");
        addCard(Zone.BATTLEFIELD, playerA, bear);
        addCard(Zone.BATTLEFIELD, playerB, vanguard);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, goNuts);
        setChoice(playerA, false); // Don't pay Teamwork 3
        setModeChoice(playerA, "1");
        addTarget(playerA, bear);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();

        assertPermanentCount(playerA, "Robot Hero Token", 0);
    }
}
