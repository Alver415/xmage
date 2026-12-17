package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class TheMeasureOfAManTest extends CardTestPlayerBase {

    private static final String saga = "The Measure of a Man";

    @Test
    public void test_ExileInvestigateReturn() {
        // I -- Exile up to one target nontoken artifact or creature.
        // II -- Investigate.
        // III -- Return the exiled card to the battlefield under its owner's control. You gain 2 life.
        addCard(Zone.HAND, playerA, saga);
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 3);
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, saga);
        addTarget(playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(5, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerB, "Grizzly Bears", 1);
        assertPermanentCount(playerA, "Clue Token", 1);
        assertLife(playerA, 20 + 2);
        assertGraveyardCount(playerA, saga, 1);
    }
}
