package org.mage.test.timeline;

import mage.cards.decks.Deck;
import mage.cards.decks.DeckCardLists;
import mage.cards.decks.importer.DeckImporter;
import mage.cards.repository.CardScanner;
import mage.constants.PhaseStep;
import mage.constants.RangeOfInfluence;
import mage.game.Game;
import mage.game.GameException;
import mage.game.GameFingerprint;
import mage.game.GameOptions;
import mage.game.CommanderFreeForAllMatch;
import mage.game.TwoPlayerMatch;
import mage.game.match.Match;
import mage.game.match.MatchOptions;
import mage.game.timeline.SavedGameJson;
import mage.game.timeline.TimelineRecord;
import mage.game.timeline.TimelineRecordJson;
import mage.players.Player;
import mage.players.RecordingPlayer;
import org.junit.Assert;
import org.junit.BeforeClass;
import org.junit.Test;
import org.mage.test.player.TestPlayer;
import org.mage.test.serverside.base.MageTestPlayerBase;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * A saved game loaded into a new match (MatchOptions.setSavedGame): new players with new ids, who joined in another
 * order, with decks made again from their decklists. The match rebuilds the saved game's starting state (seeds, seat
 * order, the cards and their ids), and the game replays to the same point.
 * <p>
 * The players have no script, so their AI makes every decision of the first game: mulligans, lands, spells, attacks.
 */
public class SavedGameMatchTest extends MageTestPlayerBase {

    private static final int STOP_TURN = 5;

    @BeforeClass
    public static void scanCards() {
        // the decks are read by card name: an empty card database (reset after an engine build) gives empty decks
        CardScanner.scan();
    }

    private static Match newMatch(String savedGame, List<String> seats) {
        return newMatch("Two Player Duel", TwoPlayerMatch::new, savedGame, seats);
    }

    private static Match newMatch(String gameType, Function<MatchOptions, Match> type, String savedGame, List<String> seats) {
        MatchOptions options = new MatchOptions("saved game test", gameType, false);
        options.setTimelineEnabled(true);
        options.setDeckType(gameType.contains("Commander") ? "Variant Magic - Commander" : "Constructed - Vintage");
        if (savedGame != null) {
            options.setSavedGame(savedGame, seats);
        }
        return type.apply(options);
    }

    private TestPlayer seat(Match match, String name, String deckFile) throws Exception {
        return seat(match, name, DeckImporter.importDeckFromFile(deckFile, true));
    }

    private TestPlayer seat(Match match, String name, DeckCardLists list) throws Exception {
        TestPlayer player = createPlayer(name, RangeOfInfluence.ONE);
        player.setTestMode(true);
        match.addPlayer(player, Deck.load(list, false, false));
        return player;
    }

    private Game play(Match match) throws GameException {
        match.startGame();
        Game game = match.getGame();
        for (Player player : game.getPlayers().values()) {
            // the game's cards are made again from the decklist (MatchImpl.initGame): all of them
            int joined = match.getPlayer(player.getId()).getDeck().getCards().size();
            Assert.assertTrue(player.getName() + " joined with " + joined + " cards, the game has "
                    + player.getLibrary().size(), joined > 0 && player.getLibrary().size() == joined);
        }
        GameOptions options = new GameOptions();
        options.testMode = true;
        options.timelineEnabled = true;
        options.stopOnTurn = STOP_TURN;
        options.stopAtStep = PhaseStep.UNTAP;
        game.setGameOptions(options);
        for (Player player : game.getPlayers().values()) {
            ((TestPlayer) RecordingPlayer.unwrap(player)).setInitialTurns(0); // a static counter
        }
        game.start(null); // as the server starts a match's first game: the game picks who chooses
        return game;
    }

    // what the game logged at its last decisions (the timeline keeps it per point)
    private static String lastLog(Game game) {
        StringBuilder text = new StringBuilder("\nlog:");
        mage.game.timeline.TimelineBranch branch = game.getTimeline().getBranch(0);
        for (int i = Math.max(0, branch.getPointCount() - 8); i < branch.getPointCount(); i++) {
            mage.game.timeline.TimelinePoint point = branch.getPoint(i);
            text.append("\n").append(point.getTurn()).append(" ").append(point.getStep()).append(" ").append(point.getDecision())
                    .append(" ").append(point.getLog()).append(" / ").append(point.getLogAfter());
        }
        return text.toString();
    }

    private static List<String> names(Game game) {
        List<String> names = new ArrayList<>();
        game.getState().getPlayers().values().forEach(player -> names.add(player.getName()));
        return names;
    }

    // the fingerprint with the second game's player ids written as the first game's (same seat, same name)
    private static String asFirst(Game second, Game first) {
        String text = GameFingerprint.of(second);
        for (Player player : second.getState().getPlayers().values()) {
            UUID old = first.getState().getPlayers().values().stream()
                    .filter(p -> p.getName().equals(player.getName())).findFirst().get().getId();
            text = text.replace(player.getId().toString().substring(0, 8), old.toString().substring(0, 8));
        }
        return text;
    }

    @Test
    public void test_SavedGame_LoadedIntoANewMatch_ReplaysToTheSameGame() throws Exception {
        saveAndLoad("Two Player Duel", TwoPlayerMatch::new, "RB Aggro.dck", "RB Aggro.dck");
    }

    @Test
    public void test_SavedCommanderGame_LoadedIntoANewMatch_ReplaysToTheSameGame() throws Exception {
        // the commanders are the decks' sideboards: made again with the rest of the deck
        saveAndLoad("Commander Free For All", CommanderFreeForAllMatch::new, "CommanderDuel_UW.dck", "CommanderDuel.dck");
    }

    private void saveAndLoad(String gameType, Function<MatchOptions, Match> type, String deckA, String deckB) throws Exception {
        Match first = newMatch(gameType, type, null, null);
        seat(first, "PlayerA", deckA);
        seat(first, "PlayerB", deckB);
        Game played = play(first);
        // the AI's own randomness is not seeded: usually it plays to the stop turn, but it may end sooner
        Assert.assertTrue("played some turns (ended " + played.hasEnded() + ", " + played.getWinner() + ")\n"
                + GameFingerprint.of(played) + lastLog(played), played.getTurnNum() >= 2);
        TimelineRecord record = played.getTimeline().record();
        Assert.assertTrue("the AI made decisions", record.getBranches().get(0).getPoints().size() > 5);
        // the file, as the server exports it (GameController.exportTimeline)
        List<DeckCardLists> decks = new ArrayList<>();
        List<Boolean> humans = new ArrayList<>();
        for (UUID playerId : record.getPlayers()) {
            humans.add(false); // the test's players are AI-driven test players
            decks.add(first.getPlayer(playerId).getDeck().prepareCardsOnlyDeck());
        }
        String file = SavedGameJson.write(record, "test", gameType, first.getOptions().getDeckType(), played.getTurnNum(),
                names(played), humans, decks);

        // a new match from the file alone: other players (new ids), who join in the other order
        SavedGameJson saved = SavedGameJson.read(file);
        Assert.assertEquals(gameType, saved.gameType());
        Assert.assertEquals(humans, saved.humans());
        Match second = newMatch(saved.gameType(), type, saved.timeline(), saved.seatNames());
        for (int seat = saved.seatNames().size() - 1; seat >= 0; seat--) {
            seat(second, saved.seatNames().get(seat), saved.decks().get(seat));
        }
        Game loaded = play(second);

        Assert.assertEquals("seated as saved", names(played), names(loaded));
        for (Player player : loaded.getState().getPlayers().values()) {
            Assert.assertFalse("new players", record.getPlayers().contains(player.getId()));
        }
        Assert.assertEquals("the same game: cards, ids, library order, life", GameFingerprint.of(played), asFirst(loaded, played));
        Assert.assertEquals(played.getTimeline().getBranch(0).getPointCount(), loaded.getTimeline().getBranch(0).getPointCount());
    }

    @Test
    public void test_SavedGame_WithTheWrongSeats_IsRefused() throws Exception {
        Match first = newMatch(null, null);
        seat(first, "PlayerA", "RB Aggro.dck");
        seat(first, "PlayerB", "RB Aggro.dck");
        Game played = play(first);
        String json = TimelineRecordJson.write(played.getTimeline().record());

        List<String> seats = new ArrayList<>();
        seats.add("PlayerA");
        seats.add("Somebody");
        Match second = newMatch(json, seats);
        seat(second, "PlayerA", "RB Aggro.dck");
        seat(second, "PlayerB", "RB Aggro.dck");
        try {
            second.startGame();
            Assert.fail("no player named Somebody");
        } catch (GameException expected) {
            Assert.assertTrue(expected.getMessage(), expected.getMessage().contains("Somebody"));
        }
    }
}
