package org.mage.test.timeline;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.game.timeline.GameTimeline;
import mage.game.timeline.TimelineBranch;
import mage.game.timeline.TimelinePosition;
import mage.view.TimelineBranchView;
import mage.view.TimelinePointView;
import mage.view.TimelineView;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * Timeline (see mage.game.timeline.GameTimeline): going back to a decision of the game, and playing on from there.
 */
public class TimelineSeekTest extends CardTestPlayerBase {

    private void enableTimeline() {
        gameOptions.timelineEnabled = true;
    }

    /**
     * Go back to before a spell, and cast it differently: a new branch, the old future kept as the first one.
     */
    @Test
    public void test_SeekBack_DecideDifferently_NewBranch() {
        enableTimeline();
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 1);
        addCard(Zone.HAND, playerA, "Lightning Bolt", 1);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        checkLife("bolted B", 1, PhaseStep.POSTCOMBAT_MAIN, playerB, 20 - 3);

        // turn 3: back to turn 1, before the bolt, and bolt A instead
        timelineSeek(3, PhaseStep.PRECOMBAT_MAIN, playerA, 1, PhaseStep.PRECOMBAT_MAIN);
        rollbackAfterActionsStart();
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerA);
        rollbackAfterActionsEnd();

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_TURN);
        execute();

        assertLife(playerA, 20 - 3);
        assertLife(playerB, 20);
        assertGraveyardCount(playerA, "Lightning Bolt", 1);

        GameTimeline timeline = currentGame.getTimeline();
        Assert.assertEquals("old future kept, new branch", 2, timeline.getBranches().size());
        TimelineBranch branch = timeline.getBranches().get(1);
        Assert.assertEquals(0, branch.getParentId());
        Assert.assertEquals("game is at the end of the new branch",
                new TimelinePosition(1, branch.getPointCount()), timeline.getPosition());
        Assert.assertTrue("seek went back to turn 1", timeline.getBranches().get(0).getPoint(branch.getForkPoint()).getTurn() == 1);

        // what clients get (MageServer.gameGetTimeline)
        TimelineView view = timeline.inspect(t -> new TimelineView(currentGame.getId(), t, null, null));
        Assert.assertEquals(2, view.getBranches().size());
        TimelineBranchView first = view.getBranches().get(0);
        TimelineBranchView second = view.getBranches().get(1);
        Assert.assertEquals(-1, first.getParentId());
        Assert.assertEquals(0, first.getForkPoint());
        Assert.assertEquals("branch 0 has all its points", first.getPointCount(), first.getPoints().size());
        Assert.assertEquals(0, second.getParentId());
        Assert.assertEquals("own points only", second.getPointCount() - second.getForkPoint(), second.getPoints().size());
        TimelinePointView forkPoint = second.getPoints().get(0);
        Assert.assertEquals(second.getForkPoint(), forkPoint.getIndex());
        Assert.assertEquals(1, forkPoint.getTurn());
        Assert.assertEquals("PRECOMBAT_MAIN", forkPoint.getStep());
        Assert.assertEquals(playerA.getId(), forkPoint.getPlayerId());
        Assert.assertEquals("priority", forkPoint.getDecision());
        Assert.assertEquals(new TimelinePosition(1, second.getPointCount()), view.getPosition());
        Assert.assertFalse(view.isSeeking());
        Assert.assertTrue(view.getFirstSeekablePoint() >= 0);
    }

    /**
     * Go back to a later turn: the replay rebuilds the same game (the bolt was cast before the target).
     */
    @Test
    public void test_SeekBack_ReplaysTheSameGame() {
        enableTimeline();
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 1);
        addCard(Zone.HAND, playerA, "Lightning Bolt", 1);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);

        // back to turn 2: bolt already cast, the same state again
        timelineSeek(3, PhaseStep.PRECOMBAT_MAIN, playerA, 2, PhaseStep.PRECOMBAT_MAIN);
        rollbackAfterActionsStart();
        rollbackAfterActionsEnd();

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_TURN);
        execute();

        assertLife(playerB, 20 - 3);
        assertGraveyardCount(playerA, "Lightning Bolt", 1);
        assertPermanentCount(playerA, "Mountain", 1);
    }

    /**
     * Go back, then forward again to the end of the old branch: the game is where it was, on the same branch.
     */
    @Test
    public void test_SeekBack_ThenForwardToTheEnd() {
        enableTimeline();
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 1);
        addCard(Zone.HAND, playerA, "Lightning Bolt", 1);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);

        timelineSeek(3, PhaseStep.PRECOMBAT_MAIN, playerA, 1, PhaseStep.PRECOMBAT_MAIN);
        rollbackAfterActionsStart();
        // back before the bolt: forward again, to where the first seek was asked
        timelineSeekPosition(1, PhaseStep.PRECOMBAT_MAIN, playerA, 0, -1);
        rollbackAfterActionsStart();
        rollbackAfterActionsEnd();

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_TURN);
        execute();

        assertLife(playerB, 20 - 3);
        assertGraveyardCount(playerA, "Lightning Bolt", 1);
        GameTimeline timeline = currentGame.getTimeline();
        Assert.assertEquals("no new branch: nothing was decided differently", 1, timeline.getBranches().size());
        Assert.assertEquals(new TimelinePosition(0, timeline.getBranch(0).getPointCount()), timeline.getPosition());
    }

    /**
     * Go back to a choice made while a spell resolves (not just before the spell), and choose differently.
     */
    @Test
    public void test_SeekToResolutionChoice() {
        enableTimeline();
        // {1}{G} sorcery: search your library for a basic land card, put it onto the battlefield tapped
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 2);
        addCard(Zone.HAND, playerA, "Rampant Growth", 1);
        addCard(Zone.LIBRARY, playerA, "Island", 1);
        addCard(Zone.LIBRARY, playerA, "Mountain", 1);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Rampant Growth");
        addTarget(playerA, "Island");
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        checkPermanentCount("island found", 1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Island", 1);

        // turn 3: back to the search, during the spell's resolution
        timelineSeek(3, PhaseStep.PRECOMBAT_MAIN, playerA, 1, PhaseStep.PRECOMBAT_MAIN, "chooseTargetCards");
        rollbackAfterActionsStart();
        addTarget(playerA, "Mountain");
        rollbackAfterActionsEnd();

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, "Mountain", 1);
        assertPermanentCount(playerA, "Island", 0);
        assertGraveyardCount(playerA, "Rampant Growth", 1);
        Assert.assertEquals(2, currentGame.getTimeline().getBranches().size());
    }

    /**
     * After deciding differently (a new branch), jump to the end of the old branch: its future comes back.
     */
    @Test
    public void test_SwitchBackToTheOldBranch() {
        enableTimeline();
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 1);
        addCard(Zone.HAND, playerA, "Lightning Bolt", 1);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);

        // turn 3: back to turn 1, bolt A instead (branch 1)
        timelineSeek(3, PhaseStep.PRECOMBAT_MAIN, playerA, 1, PhaseStep.PRECOMBAT_MAIN);
        rollbackAfterActionsStart();
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerA);
        // turn 2 of branch 1: back to the end of branch 0, where B was bolted
        timelineSeekPosition(2, PhaseStep.PRECOMBAT_MAIN, playerA, 0, -1);
        rollbackAfterActionsStart();
        rollbackAfterActionsEnd();

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_TURN);
        execute();

        assertLife(playerA, 20);
        assertLife(playerB, 20 - 3);
        GameTimeline timeline = currentGame.getTimeline();
        Assert.assertEquals(2, timeline.getBranches().size());
        Assert.assertEquals("on the old branch again", 0, timeline.getPosition().getBranch());
    }

    /**
     * Few checkpoints kept (turn starts): a seek far back replays from an older one.
     */
    @Test
    public void test_SeekFarBack_WithFewCheckpoints() {
        enableTimeline();
        gameOptions.timelineMaxCheckpoints = 2;
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 1);
        addCard(Zone.HAND, playerA, "Lightning Bolt", 1);
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears", 1);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        attack(3, playerA, "Grizzly Bears");
        attack(5, playerA, "Grizzly Bears");
        checkLife("before seek", 6, PhaseStep.PRECOMBAT_MAIN, playerB, 20 - 3 - 2 - 2);

        // turn 7: back to turn 3, before the first attack; don't attack this time
        timelineSeek(7, PhaseStep.PRECOMBAT_MAIN, playerA, 3, PhaseStep.PRECOMBAT_MAIN);
        rollbackAfterActionsStart();
        rollbackAfterActionsEnd();

        setStrictChooseMode(true);
        setStopAt(7, PhaseStep.END_TURN);
        execute();

        // the replay rebuilt turns 1-2 (bolt), then the players decided again: no attacks were scripted any more
        assertLife(playerB, 20 - 3);
        Assert.assertEquals(2, currentGame.getTimeline().getCheckpointCount());
    }
}
