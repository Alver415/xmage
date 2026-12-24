package org.mage.test.timeline;

import mage.cards.decks.Deck;
import mage.cards.decks.importer.DeckImporter;
import mage.cards.repository.CardScanner;
import mage.constants.MultiplayerAttackOption;
import mage.constants.RangeOfInfluence;
import mage.game.FreeForAllMatch;
import mage.game.Game;
import mage.game.match.Match;
import mage.game.match.MatchOptions;
import mage.players.Player;
import mage.players.PlayerList;
import org.junit.Assert;
import org.junit.BeforeClass;
import org.junit.Test;
import org.mage.test.serverside.base.MageTestPlayerBase;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A match with a seat order (MatchOptions.setSeatOrder) seats its players in it instead of a shuffled one, so the turn
 * passes in that order.
 */
public class SeatOrderMatchTest extends MageTestPlayerBase {

    private static final int GAMES = 5; // a shuffle would not give the same order every time

    @BeforeClass
    public static void scanCards() {
        CardScanner.scan();
    }

    private List<String> turnOrder(Long seed, List<String> order, String... joined) throws Exception {
        MatchOptions options = new MatchOptions("seat order test", "Free For All", false);
        options.setDeckType("Constructed - Vintage");
        options.setAttackOption(MultiplayerAttackOption.LEFT);
        options.setRange(RangeOfInfluence.ALL);
        options.setGameSeed(seed);
        options.setSeatOrder(order);
        Match match = new FreeForAllMatch(options);
        for (String name : joined) {
            match.addPlayer(createPlayer(name, RangeOfInfluence.ALL),
                    Deck.load(DeckImporter.importDeckFromFile("RB Aggro.dck", true), false, false));
        }
        match.startGame();
        Game game = match.getGame();
        PlayerList players = game.getState().getPlayerList();
        players.setCurrent(playerNamed(game, order.get(0)).getId());
        List<String> names = new ArrayList<>();
        names.add(order.get(0));
        for (int i = 1; i < joined.length; i++) {
            names.add(players.getNext(game, false).getName()); // as the game passes the turn
        }
        return names;
    }

    private static Player playerNamed(Game game, String name) {
        for (Player player : game.getPlayers().values()) {
            if (player.getName().equals(name)) {
                return player;
            }
        }
        throw new AssertionError("no player " + name);
    }

    @Test
    public void test_Named_SitInTheOrder() throws Exception {
        List<String> order = Arrays.asList("White", "Red", "Blue", "Green");
        for (int i = 0; i < GAMES; i++) {
            Assert.assertEquals(order, turnOrder(null, order, "Green", "White", "Blue", "Red"));
            Assert.assertEquals("a seed too", order, turnOrder((long) i, order, "Red", "Green", "White", "Blue"));
        }
    }

    @Test
    public void test_Unnamed_TakeThePlacesLeft() throws Exception {
        List<String> order = Arrays.asList("White", "Red", "Blue", "Green");
        for (int i = 0; i < GAMES; i++) {
            Assert.assertEquals(Arrays.asList("White", "Bob", "Blue", "Carol"), turnOrder(null, order, "Bob", "Blue", "Carol", "White"));
        }
    }
}
