package org.mage.test.timeline;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.game.timeline.GameTimeline;
import mage.game.timeline.GameBranch;
import mage.game.timeline.TimelinePosition;
import mage.view.TimelineBranchView;
import mage.view.TimelinePointView;
import mage.view.TimelineView;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.player.TestPlayer;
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
        GameBranch branch = timeline.getBranches().get(1);
        Assert.assertEquals(0, branch.getParentId());
        Assert.assertEquals("game is at the end of the new branch",
                new TimelinePosition(1, branch.getPointCount()), timeline.getPosition());
        Assert.assertTrue("seek went back to turn 1", timeline.getBranches().get(0).getPoint(branch.getForkPoint()).getTurn() == 1);

        // what clients get (MageServer.gameGetTimeline)
        TimelineView<TimelinePointView> view = timeline.inspect(t -> new TimelineView<>(t, TimelinePointView::new, null, null));
        Assert.assertEquals(2, view.getBranches().size());
        TimelineBranchView<TimelinePointView> first = view.getBranches().get(0);
        TimelineBranchView<TimelinePointView> second = view.getBranches().get(1);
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
        GameTimeline timeline = currentGame.getTimeline();
        Assert.assertEquals("the same decisions again: no new branch", 1, timeline.getBranches().size());
        Assert.assertEquals(new TimelinePosition(0, timeline.getBranch(0).getPointCount()), timeline.getPosition());
    }

    /**
     * Go back to before a spell, and cast it the same way again: the game follows its branch on, no new one.
     */
    @Test
    public void test_SeekBack_DecideTheSame_NoNewBranch() {
        enableTimeline();
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 1);
        addCard(Zone.HAND, playerA, "Lightning Bolt", 1);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);

        timelineSeek(3, PhaseStep.PRECOMBAT_MAIN, playerA, 1, PhaseStep.PRECOMBAT_MAIN);
        rollbackAfterActionsStart();
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        rollbackAfterActionsEnd();

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_TURN);
        execute();

        assertLife(playerB, 20 - 3);
        assertGraveyardCount(playerA, "Lightning Bolt", 1);
        // The same bolt: no branch forks at it, the game followed branch 0 on. (A test player's later passes can
        // still fork: what its priority returns depends on its script, which differs after a seek; a human's doesn't.)
        GameTimeline timeline = currentGame.getTimeline();
        int bolt = firstPoint(timeline.getBranch(0), 1, PhaseStep.PRECOMBAT_MAIN, playerA);
        for (GameBranch branch : timeline.getBranches()) {
            if (branch.getId() != 0) {
                Assert.assertEquals("forks from the followed branch", 0, branch.getParentId());
                Assert.assertTrue("not at the bolt: it was followed", branch.getForkPoint() > bolt);
            }
        }
    }

    /**
     * A point keeps what the game log said while its decision was made, and after it until the next one: the cast
     * with the decision that cast it, the resolution after the pass that let it resolve.
     */
    @Test
    public void test_Log_TellsWhatTheDecisionDidAndWhatFollowed() {
        enableTimeline();
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 1);
        addCard(Zone.HAND, playerA, "Lightning Bolt", 1);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.END_TURN);
        execute();

        GameTimeline timeline = currentGame.getTimeline();
        GameBranch branch = timeline.getBranch(0);
        int bolt = firstPoint(branch, 1, PhaseStep.PRECOMBAT_MAIN, playerA);
        Assert.assertTrue("the cast: " + branch.getPoint(bolt).getLog(),
                branch.getPoint(bolt).getLog().stream().anyMatch(line -> line.contains("casts") && line.contains("Lightning Bolt")));
        // A passes with the bolt on the stack, then B passes: it resolves after B's pass
        Assert.assertTrue(branch.getPoint(bolt + 1).getLog().isEmpty());
        Assert.assertTrue(branch.getPoint(bolt + 1).getLogAfter().isEmpty());
        Assert.assertEquals(playerB.getId(), branch.getPoint(bolt + 2).getPlayerId());
        Assert.assertTrue("a pass does nothing: " + branch.getPoint(bolt + 2).getLog(), branch.getPoint(bolt + 2).getLog().isEmpty());
        Assert.assertTrue("the resolution: " + branch.getPoint(bolt + 2).getLogAfter(),
                branch.getPoint(bolt + 2).getLogAfter().stream().anyMatch(line -> line.contains("loses 3 life")));
        for (int i = 0; i < branch.getPointCount(); i++) {
            Assert.assertTrue(branch.getPoint(i).getLog().size() <= GameTimeline.MAX_LOG_LINES);
            Assert.assertTrue(branch.getPoint(i).getLogAfter().size() <= GameTimeline.MAX_LOG_LINES);
        }
        TimelineView<TimelinePointView> view = timeline.inspect(t -> new TimelineView<>(t, TimelinePointView::new, null, null));
        TimelinePointView seen = view.getBranches().get(0).getPoints().get(bolt + 2);
        Assert.assertEquals("what clients get", branch.getPoint(bolt + 2).getLogAfter(), seen.getLogAfter());
    }

    /**
     * A replay that goes another way than the recorded game (here: the log lost the bolt's cast) can't reach its
     * target: the game goes to where the replay started, the turn's start, instead of failing again and again.
     */
    @Test
    public void test_ReplayFails_GameGoesToTheReplaysStart() {
        enableTimeline();
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 1);
        addCard(Zone.HAND, playerA, "Lightning Bolt", 1);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        runCode("lose the cast", 2, PhaseStep.UPKEEP, playerA, (info, player, game) -> {
            java.util.UUID bolt = game.getPlayer(playerA.getId()).getGraveyard().getCards(game).stream()
                    .filter(card -> card.getName().equals("Lightning Bolt")).findFirst().get().getId();
            java.util.List<mage.players.DecisionLog.Entry> line = game.getDecisionLog().line();
            Assert.assertTrue("the cast was recorded", line.removeIf(entry -> entry.getKind() == mage.players.DecisionLog.Kind.ACTION
                    && entry.size() > 0 && bolt.equals(entry.get(0))));
        });

        // back to after the bolt: the replay starts at turn 1, and can't cast it
        timelineSeek(3, PhaseStep.PRECOMBAT_MAIN, playerA, 1, PhaseStep.POSTCOMBAT_MAIN);
        rollbackAfterActionsStart();
        rollbackAfterActionsEnd();

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_TURN);
        execute();

        Assert.assertEquals("the game went on", 3, currentGame.getTurnNum());
        GameTimeline timeline = currentGame.getTimeline();
        Assert.assertFalse(timeline.isSeeking());
        // from turn 1's start again: the bolt is still in hand (its cast was the test's, done already)
        assertLife(playerB, 20);
        assertHandCount(playerA, "Lightning Bolt", 1);
    }

    /**
     * Same as above, outside a priority: here the game asks for blockers where the log has none.
     */
    @Test
    public void test_ReplayFailsInCombat_GameGoesToTheReplaysStart() {
        enableTimeline();
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears", 1);

        attack(1, playerA, "Grizzly Bears");
        runCode("lose the blocks", 2, PhaseStep.UPKEEP, playerA, (info, player, game) -> {
            java.util.List<mage.players.DecisionLog.Entry> line = game.getDecisionLog().line();
            Assert.assertTrue("the blocks were asked for", line.removeIf(entry -> "selectBlockers".equals(entry.getName())));
        });

        timelineSeek(3, PhaseStep.PRECOMBAT_MAIN, playerA, 1, PhaseStep.POSTCOMBAT_MAIN);
        rollbackAfterActionsStart();
        rollbackAfterActionsEnd();

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_TURN);
        execute();

        Assert.assertEquals("the game went on", 3, currentGame.getTurnNum());
        Assert.assertFalse(currentGame.getTimeline().isSeeking());
        // from turn 1's start again: the attack was the test's, done already
        assertLife(playerB, 20);
    }

    /**
     * A player holds the game: it waits before its next decision (AI players' too), goes where seeks take it and
     * waits there, and plays on from there once released.
     */
    @Test
    public void test_Hold_GameWaitsAndGoesWhereSeeksTakeIt() throws Exception {
        enableTimeline();
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 1);
        addCard(Zone.HAND, playerA, "Lightning Bolt", 1);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);

        java.util.List<String> events = new java.util.concurrent.CopyOnWriteArrayList<>();
        java.util.concurrent.atomic.AtomicReference<Throwable> failed = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.atomic.AtomicReference<TimelinePosition> heldAt = new java.util.concurrent.atomic.AtomicReference<>();
        runCode("hold", 2, PhaseStep.UPKEEP, playerA, (info, player, game) -> {
            GameTimeline timeline = game.getTimeline();
            timeline.addListener(event -> events.add(event.getKind().name()));
            // what players are sent to redraw the game
            game.addTableEventListener(event -> {
                if (event.getEventType() == mage.game.events.TableEvent.EventType.UPDATE) {
                    events.add("UPDATE");
                }
            });
            Assert.assertTrue(timeline.hold(playerA.getId()));
            Assert.assertFalse("held already", timeline.hold(playerB.getId()));
            int bolt = firstPoint(timeline.getBranch(0), 1, PhaseStep.PRECOMBAT_MAIN, playerA);
            // another thread, as a client: back to before the bolt, then, once the game waits there, let it go on
            Thread driver = new Thread(() -> {
                try {
                    Thread.sleep(200);
                    Assert.assertTrue("the game waits", timeline.getPosition().getPoint() > bolt);
                    game.seekTimeline(new TimelinePosition(0, bolt));
                    long until = System.currentTimeMillis() + 20000;
                    while (timeline.isSeeking() && System.currentTimeMillis() < until) {
                        Thread.sleep(20);
                    }
                    Thread.sleep(200);
                    heldAt.set(timeline.getPosition());
                    timeline.release(playerB.getId());
                } catch (Throwable e) {
                    failed.set(e);
                    timeline.release(null);
                }
            });
            driver.setDaemon(true);
            driver.start();
        });

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_TURN);
        execute();

        if (failed.get() != null) {
            throw new AssertionError("the driver failed", failed.get());
        }
        GameTimeline timeline = currentGame.getTimeline();
        int bolt = firstPoint(timeline.getBranch(0), 1, PhaseStep.PRECOMBAT_MAIN, playerA);
        Assert.assertEquals("waited where the seek took it, before the bolt", new TimelinePosition(0, bolt), heldAt.get());
        java.util.List<String> held = events.subList(events.indexOf("HELD"), events.indexOf("RELEASED") + 1).stream()
                .filter(kind -> !kind.startsWith("POINT") && !kind.equals("BRANCH_ADDED") && !kind.equals("MOVED"))
                .collect(java.util.stream.Collectors.toList());
        // waiting, the game is sent to the players as it is (it asks nothing, so nothing else would show it)
        Assert.assertEquals(java.util.Arrays.asList("HELD", "UPDATE", "SEEK_STARTED", "SEEK_DONE", "UPDATE", "RELEASED"), held);
        Assert.assertNull(timeline.getHeldBy());
        // played on from before the bolt: its cast was done already, so no bolt this time
        assertLife(playerB, 20);
        assertHandCount(playerA, "Lightning Bolt", 1);
    }

    /** Index of the first decision of the player in the turn and step along the branch's own points. */
    private static int firstPoint(GameBranch branch, int turn, PhaseStep step, TestPlayer player) {
        for (mage.game.timeline.TimelinePoint point : branch.getPoints()) {
            if (point.getTurn() == turn && point.getStep() == step && player.getId().equals(point.getPlayerId())) {
                return point.getIndex();
            }
        }
        throw new AssertionError("no decision of " + player.getName() + " in turn " + turn + " " + step);
    }

    /**
     * Decide differently (a new branch), go back to the same point, and decide as on that new branch: the game
     * follows it, no third branch.
     */
    @Test
    public void test_SeekBack_DecideAsAnotherBranch_FollowsIt() {
        enableTimeline();
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 1);
        addCard(Zone.HAND, playerA, "Lightning Bolt", 1);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);

        // turn 3: back before the bolt, bolt A instead (branch 1)
        timelineSeek(3, PhaseStep.PRECOMBAT_MAIN, playerA, 1, PhaseStep.PRECOMBAT_MAIN);
        rollbackAfterActionsStart();
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerA);
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        // turn 2 of branch 1: back before the bolt again, and bolt A again
        timelineSeek(2, PhaseStep.PRECOMBAT_MAIN, playerA, 1, PhaseStep.PRECOMBAT_MAIN);
        rollbackAfterActionsStart();
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerA);
        rollbackAfterActionsEnd();

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_TURN);
        execute();

        assertLife(playerA, 20 - 3);
        assertLife(playerB, 20);
        // The bolt at A was followed on branch 1: no branch forks from branch 0 at the bolt again (see above for forks
        // after it).
        GameTimeline timeline = currentGame.getTimeline();
        GameBranch boltAtA = timeline.getBranch(1);
        Assert.assertEquals(0, boltAtA.getParentId());
        for (GameBranch branch : timeline.getBranches()) {
            if (branch.getId() > 1) {
                Assert.assertEquals("forks from the followed branch", 1, branch.getParentId());
                Assert.assertTrue("not at the bolt: it was followed", branch.getForkPoint() > boltAtA.getForkPoint());
            }
        }
        Assert.assertTrue("on branch 1 or a later fork of it", timeline.getPosition().getBranch() >= 1);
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
     * Go back to the choice of a trigger's target, made as the game puts it on the stack (in no other decision).
     */
    @Test
    public void test_SeekToTriggerTarget() {
        enableTimeline();
        // When Flametongue Kavu enters the battlefield, it deals 4 damage to target creature.
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 4);
        addCard(Zone.HAND, playerA, "Flametongue Kavu", 1);
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears", 1);
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant", 1);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Flametongue Kavu");
        addTarget(playerA, "Grizzly Bears");
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        checkPermanentCount("bears died", 1, PhaseStep.POSTCOMBAT_MAIN, playerB, "Grizzly Bears", 0);

        timelineSeek(3, PhaseStep.PRECOMBAT_MAIN, playerA, 1, PhaseStep.PRECOMBAT_MAIN, "chooseTarget");
        rollbackAfterActionsStart();
        addTarget(playerA, "Hill Giant");
        rollbackAfterActionsEnd();

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerB, "Grizzly Bears", 1);
        assertPermanentCount(playerB, "Hill Giant", 0);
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
