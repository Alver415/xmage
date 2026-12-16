package org.mage.test.determinism;

import mage.constants.PhaseStep;
import mage.game.Game;
import mage.players.Player;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Rules-level randomness comes from the game's own seeded GameRandom: it must follow game copies
 * (AI simulations) and rollbacks/undo, and the same seed must give the same results.
 */
public class GameRandomDeterminismTest extends CardTestPlayerBase {

    private static List<Integer> rolls(Game game, int count) {
        List<Integer> res = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            res.add(game.getRandom().nextInt(1000));
        }
        return res;
    }

    private static List<UUID> shuffledLibrary(Game game, UUID playerId) {
        Player player = game.getPlayer(playerId);
        player.getLibrary().shuffle(game.getRandom());
        return player.getLibrary().getCardList();
    }

    @Test
    public void test_GameCopyContinuesSameRandom() {
        setStopAt(1, PhaseStep.PRECOMBAT_MAIN);
        execute();

        Game copy = currentGame.copy();
        Assert.assertEquals(currentGame.getRandomSeed(), copy.getRandomSeed());
        Assert.assertTrue("test needs a library to shuffle", currentGame.getPlayer(playerA.getId()).getLibrary().size() > 5);
        Assert.assertEquals("copy must shuffle like the original",
                shuffledLibrary(currentGame, playerA.getId()), shuffledLibrary(copy, playerA.getId()));
        Assert.assertEquals(rolls(currentGame, 20), rolls(copy, 20));

        // a simulation drawing from its copy must not move the real game's generator
        Game simulation = currentGame.copy();
        rolls(simulation, 5);
        Assert.assertEquals(rolls(currentGame.copy(), 10), rolls(currentGame, 10));
    }

    @Test
    public void test_SameSeedSameResults() {
        setStopAt(1, PhaseStep.PRECOMBAT_MAIN);
        execute();

        Game first = currentGame.copy();
        Game second = currentGame.copy();
        Game other = currentGame.copy();
        first.setRandomSeed(42);
        second.setRandomSeed(42);
        other.setRandomSeed(43);

        List<UUID> firstLibrary = shuffledLibrary(first, playerA.getId());
        Assert.assertEquals(firstLibrary, shuffledLibrary(second, playerA.getId()));
        Assert.assertNotEquals(firstLibrary, shuffledLibrary(other, playerA.getId()));
        Assert.assertEquals(rolls(first, 20), rolls(second, 20));
    }

    @Test
    public void test_UndoRestoresRandom() {
        setStopAt(1, PhaseStep.PRECOMBAT_MAIN);
        execute();

        // undo (bookmark restore) and turn rollback share GameState.restore: cancelling an action
        // must bring the generator back too, so it can't be used to re-roll random results
        int bookmark = currentGame.bookmarkState();
        List<Integer> before = rolls(currentGame, 10);
        currentGame.restoreState(bookmark, "test");
        Assert.assertEquals(before, rolls(currentGame, 10));
    }
}
