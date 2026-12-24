package org.mage.test.timeline;

import mage.constants.PhaseStep;
import mage.game.timeline.TimelinePosition;
import mage.game.match.MatchPlayer;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.player.TestPlayer;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * The match records the last end of a game that was played on after its end (Match.endGame).
 */
public class MatchResultTest extends CardTestPlayerBase {

    private void assertWins(TestPlayer player, int wins, boolean matchWinner) {
        MatchPlayer matchPlayer = currentMatch.getPlayer(player.getId());
        Assert.assertEquals(player.getName(), wins, matchPlayer.getWins());
        Assert.assertEquals(player.getName(), matchWinner, matchPlayer.isMatchWinner());
    }

    @Test
    public void test_PlayedOnToAnotherEnd_OnlyTheLastCounts() {
        gameOptions.timelineEnabled = true;
        concede(2, PhaseStep.UPKEEP, playerB);
        setStopAt(4, PhaseStep.END_TURN);
        execute();
        Assert.assertTrue(playerA.hasWon());

        currentMatch.getOptions().setWinsNeeded(1);
        currentMatch.getGames().add(currentGame);
        currentMatch.setGameOpen(true);
        currentMatch.endGame();
        assertWins(playerA, 1, true);
        Assert.assertFalse("not final yet", currentMatch.hasEnded());

        // back to turn 1, and this time the other one loses
        int turnOne = 0;
        while (currentGame.getTimeline().getBranch(0).getPoint(turnOne).getTurn() < 1) {
            turnOne++;
        }
        TimelinePosition start = new TimelinePosition(0, turnOne + 1);
        Assert.assertTrue(currentGame.playOnAfterEnd(() -> {
            currentGame.seekTimeline(start);
            return false;
        }));
        currentGame.concede(playerA.getId());
        Assert.assertTrue(currentGame.hasEnded());
        currentMatch.endGame();
        assertWins(playerA, 0, false);
        assertWins(playerB, 1, true);
        Assert.assertEquals(1, currentMatch.getGamesInfo().size());
        currentMatch.setGameOpen(false);
        Assert.assertTrue(currentMatch.hasEnded());
        Assert.assertEquals(playerA.getId(), currentMatch.getChooser());
    }
}
