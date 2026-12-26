package org.mage.test.timeline;

import mage.constants.PhaseStep;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestMultiPlayerBase;

/**
 * Timeline (see mage.game.timeline.GameTimeline): after going back, the turn passes the same way around the table.
 */
public class TimelineTurnOrderTest extends CardTestMultiPlayerBase {

    @Test
    public void test_SeekBack_SameTurnOrder() {
        // Player order: A -> D -> C -> B
        gameOptions.timelineEnabled = true;

        // turn 3 is C's in both directions, turn 4 is not
        timelineSeek(3, PhaseStep.PRECOMBAT_MAIN, playerC, 1, PhaseStep.PRECOMBAT_MAIN);
        rollbackAfterActionsStart();
        rollbackAfterActionsEnd();

        setStrictChooseMode(true);
        setStopAt(4, PhaseStep.PRECOMBAT_MAIN);
        execute();

        Assert.assertEquals("turn 4", playerB.getName(), currentGame.getPlayer(currentGame.getActivePlayerId()).getName());
    }
}
