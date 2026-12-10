package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class SpockVoiceOfReasonTest extends CardTestPlayerBase {

    private static final String spock = "Spock, Voice of Reason";

    @Test
    public void test_DrawForEachNontokenPermanentEnteredThisTurn() {
        // {2}, {T}: Draw a card for each nontoken permanent you control that entered this turn.
        addCard(Zone.BATTLEFIELD, playerA, spock);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 1);
        addCard(Zone.HAND, playerA, "Forest");
        addCard(Zone.HAND, playerA, "Grizzly Bears");

        playLand(3, PhaseStep.PRECOMBAT_MAIN, playerA, "Forest");
        castSpell(3, PhaseStep.PRECOMBAT_MAIN, playerA, "Grizzly Bears");
        activateAbility(3, PhaseStep.POSTCOMBAT_MAIN, playerA, "{2}, {T}");

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_TURN);
        execute();

        // turn 3 draw + Forest and Grizzly Bears entered this turn
        assertHandCount(playerA, 1 + 2);
    }
}
