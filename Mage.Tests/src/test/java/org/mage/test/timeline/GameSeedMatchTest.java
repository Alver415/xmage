package org.mage.test.timeline;

import mage.cards.decks.Deck;
import mage.cards.decks.importer.DeckImporter;
import mage.cards.repository.CardScanner;
import mage.constants.RangeOfInfluence;
import mage.game.Game;
import mage.game.TwoPlayerMatch;
import mage.game.match.Match;
import mage.game.match.MatchOptions;
import mage.players.Player;
import org.junit.Assert;
import org.junit.BeforeClass;
import org.junit.Test;
import org.mage.test.player.TestPlayer;
import org.mage.test.serverside.base.MageTestPlayerBase;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A match with a game seed (MatchOptions.setGameSeed) starts its games from it: the same seed gives the same seating,
 * the same random seed and the same object ids; another seed gives other ones.
 */
public class GameSeedMatchTest extends MageTestPlayerBase {

    @BeforeClass
    public static void scanCards() {
        CardScanner.scan();
    }

    private Game started(Long seed) throws Exception {
        MatchOptions options = new MatchOptions("seed test", "Two Player Duel", false);
        options.setDeckType("Constructed - Vintage");
        options.setTimelineEnabled(true); // players and cards get the game's own ids
        options.setGameSeed(seed);
        Match match = new TwoPlayerMatch(options);
        for (String name : new String[]{"PlayerA", "PlayerB"}) {
            TestPlayer player = createPlayer(name, RangeOfInfluence.ONE);
            match.addPlayer(player, Deck.load(DeckImporter.importDeckFromFile("RB Aggro.dck", true), false, false));
        }
        match.startGame();
        return match.getGame();
    }

    private static List<String> seating(Game game) {
        List<String> names = new ArrayList<>();
        for (Player player : game.getState().getPlayers().values()) {
            names.add(player.getName());
        }
        return names;
    }

    private static List<UUID> libraryIds(Game game) {
        List<UUID> ids = new ArrayList<>();
        for (Player player : game.getState().getPlayers().values()) {
            ids.addAll(player.getLibrary().getCardList());
        }
        return ids;
    }

    @Test
    public void test_SameSeed_SameStart() throws Exception {
        Game first = started(42L);
        Game second = started(42L);
        Assert.assertEquals(first.getRandomSeed(), second.getRandomSeed());
        Assert.assertEquals(seating(first), seating(second));
        Assert.assertFalse(libraryIds(first).isEmpty());
        Assert.assertEquals("the cards get the same ids", libraryIds(first), libraryIds(second));
    }

    @Test
    public void test_OtherSeed_OtherStart() throws Exception {
        Game first = started(42L);
        Game other = started(43L);
        Assert.assertNotEquals(first.getRandomSeed(), other.getRandomSeed());
        Assert.assertNotEquals(libraryIds(first), libraryIds(other));
    }

    @Test
    public void test_NoSeed_RandomStart() throws Exception {
        Assert.assertNotEquals(started(null).getRandomSeed(), started(null).getRandomSeed());
    }
}
