package org.mage.test.timeline;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.game.timeline.GameTimeline;
import mage.game.timeline.TimelineBranch;
import mage.game.timeline.TimelineEvent;
import mage.game.timeline.TimelinePoint;
import mage.game.timeline.TimelinePosition;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.player.TestPlayer;
import org.mage.test.serverside.base.CardTestMultiPlayerBaseWithRangeAll;

import java.util.ArrayList;
import java.util.List;

/**
 * Going back on the timeline of a game that ended, and playing on from there to another end (Game.playOnAfterEnd).
 */
public class TimelineAfterEndTest extends CardTestMultiPlayerBaseWithRangeAll {

    /**
     * Goes to the position and plays on from there. True: until another end.
     */
    private boolean playOnFrom(TimelinePosition position) {
        boolean played = currentGame.playOnAfterEnd(() -> {
            currentGame.seekTimeline(position);
            return false;
        });
        Assert.assertTrue("the game waited for the seek", played);
        return currentGame.hasEnded();
    }

    private TimelinePosition firstPoint(int turn, PhaseStep step, TestPlayer player) {
        TimelineBranch branch = currentGame.getTimeline().getBranch(0);
        for (TimelinePoint point : branch.getPoints()) {
            if (point.getTurn() == turn && point.getStep() == step && player.getId().equals(point.getPlayerId())) {
                return new TimelinePosition(0, point.getIndex());
            }
        }
        throw new AssertionError("no decision of " + player.getName() + " in turn " + turn + " " + step);
    }

    private void bolt(TestPlayer target, int life) {
        gameOptions.timelineEnabled = true;
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 1);
        addCard(Zone.HAND, playerA, "Lightning Bolt", 1);
        setLife(target, life);
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", target);
    }

    private void concedeAll(int turn, PhaseStep step, TestPlayer... players) {
        for (TestPlayer player : players) {
            concede(turn, step, player);
        }
    }

    @Test
    public void test_LethalDamage_PlayedOnWithoutIt() {
        bolt(playerB, 3);
        concedeAll(1, PhaseStep.UPKEEP, playerC, playerD);
        setStopAt(3, PhaseStep.END_TURN);
        execute();
        Assert.assertTrue(currentGame.hasEnded());
        Assert.assertTrue(playerB.hasLost());
        Assert.assertTrue(playerA.hasWon());

        // the bolt's cast was scripted once, so this time there is none
        Assert.assertFalse("no end", playOnFrom(firstPoint(1, PhaseStep.PRECOMBAT_MAIN, playerA)));
        Assert.assertEquals("the game went on", 3, currentGame.getTurnNum());
        Assert.assertTrue(playerA.isInGame());
        Assert.assertTrue(playerB.isInGame());
        Assert.assertNull(currentGame.getEndTime());
        assertLife(playerB, 3);
        assertHandCount(playerA, "Lightning Bolt", 1);
        Assert.assertEquals("another line", 2, currentGame.getTimeline().getBranches().size());
    }

    @Test
    public void test_ToTheEndAgain_EndsAgain() {
        bolt(playerB, 3);
        concedeAll(1, PhaseStep.UPKEEP, playerC, playerD);
        setStopAt(3, PhaseStep.END_TURN);
        execute();
        GameTimeline timeline = currentGame.getTimeline();
        String winner = currentGame.getWinner();
        TimelinePosition end = timeline.getPosition();
        List<TimelineEvent.Kind> events = new ArrayList<>();
        timeline.addListener(event -> events.add(event.getKind()));

        // no decision comes after the end, but the seek is done
        Assert.assertTrue(playOnFrom(end));
        currentGame.playOnAfterEnd(() -> true);
        Assert.assertFalse(timeline.isSeeking());
        Assert.assertEquals(end, timeline.getPosition());
        Assert.assertTrue(events.contains(TimelineEvent.Kind.SEEK_DONE));
        Assert.assertEquals(winner, currentGame.getWinner());
        Assert.assertEquals("nothing new", 1, timeline.getBranches().size());

        // and back from there
        Assert.assertFalse(playOnFrom(firstPoint(1, PhaseStep.PRECOMBAT_MAIN, playerA)));
        assertLife(playerB, 3);
    }

    @Test
    public void test_EveryoneElseConceded_AllBackIn() {
        gameOptions.timelineEnabled = true;
        concedeAll(2, PhaseStep.UPKEEP, playerB, playerC, playerD);
        setStopAt(6, PhaseStep.END_TURN);
        execute();
        Assert.assertTrue(currentGame.hasEnded());
        Assert.assertTrue(playerA.hasWon());

        Assert.assertFalse(playOnFrom(firstPoint(1, PhaseStep.PRECOMBAT_MAIN, playerA)));
        Assert.assertEquals("everyone has a turn again", 6, currentGame.getTurnNum());
        for (TestPlayer player : new TestPlayer[]{playerA, playerB, playerC, playerD}) {
            Assert.assertTrue(player.getName(), player.isInGame());
        }
    }

    @Test
    public void test_Draw() {
        gameOptions.timelineEnabled = true;
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 5);
        addCard(Zone.HAND, playerA, "Earthquake", 1);
        for (TestPlayer player : new TestPlayer[]{playerA, playerB, playerC, playerD}) {
            setLife(player, 2);
        }
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Earthquake");
        setChoice(playerA, "X=2");
        setStopAt(2, PhaseStep.END_TURN);
        execute();
        Assert.assertTrue(currentGame.hasEnded());
        Assert.assertTrue("a draw", currentGame.isADraw());

        Assert.assertFalse(playOnFrom(firstPoint(1, PhaseStep.PRECOMBAT_MAIN, playerA)));
        Assert.assertEquals(2, currentGame.getTurnNum());
        Assert.assertTrue(playerA.isInGame());
        assertLife(playerB, 2);
    }

    /**
     * While the game still runs: back to before a player was out, who plays again.
     */
    @Test
    public void test_SeekPastAnElimination_PlayerIsBack() {
        bolt(playerC, 3);
        timelineSeek(5, PhaseStep.PRECOMBAT_MAIN, playerA, 1, PhaseStep.PRECOMBAT_MAIN);
        setStopAt(6, PhaseStep.END_TURN);
        execute();
        Assert.assertFalse(currentGame.hasEnded());
        Assert.assertTrue(playerC.isInGame());
        assertLife(playerC, 3);
        Assert.assertTrue("C had a turn", playerC.getTurns() > 0);
    }

    @Test
    public void test_NobodyGoesBack_Closed() {
        bolt(playerB, 3);
        concedeAll(1, PhaseStep.UPKEEP, playerC, playerD);
        setStopAt(3, PhaseStep.END_TURN);
        execute();
        Assert.assertFalse(currentGame.playOnAfterEnd(() -> true));
        Assert.assertTrue(currentGame.hasEnded());
        try {
            currentGame.seekTimeline(firstPoint(1, PhaseStep.PRECOMBAT_MAIN, playerA));
            Assert.fail("closed");
        } catch (IllegalStateException e) {
            Assert.assertEquals("the game is over", e.getMessage());
        }
    }
}
