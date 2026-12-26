package org.mage.test.serverside.tournament;

import mage.cards.Card;
import mage.cards.Sets;
import mage.cards.decks.Deck;
import mage.cards.decks.DeckCardLists;
import mage.cards.repository.CardScanner;
import mage.constants.RangeOfInfluence;
import mage.game.FakeMatch;
import mage.game.draft.Draft;
import mage.game.draft.DraftOptions;
import mage.game.draft.DraftPlayer;
import mage.game.events.Listener;
import mage.game.events.TableEvent;
import mage.game.match.MatchOptions;
import mage.game.timeline.SavedGameJson;
import mage.game.timeline.TimelineBranch;
import mage.game.timeline.TimelineEvent;
import mage.game.timeline.TimelinePosition;
import mage.game.timeline.TimelineRecord;
import mage.game.timeline.TournamentPoint;
import mage.game.timeline.TournamentTimeline;
import mage.game.tournament.LimitedOptions;
import mage.game.tournament.MultiplayerRound;
import mage.game.tournament.Tournament;
import mage.game.tournament.TournamentImpl;
import mage.game.tournament.TournamentOptions;
import mage.game.tournament.TournamentPlayer;
import mage.game.tournament.TournamentType;
import mage.player.ai.ComputerPlayer;
import mage.players.PlayerType;
import mage.tournament.*;
import org.junit.After;
import org.junit.Assert;
import org.junit.BeforeClass;
import org.junit.Test;
import org.mage.test.serverside.base.MageTestPlayerBase;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * A tournament on its timeline (TournamentTimeline): four of XMage's bots draft, build decks and play one game, and the
 * table goes back and forward between all of it. The game itself is a stub here.
 */
public class TournamentTimelineTest extends MageTestPlayerBase {

    private static final int SEATS = 4;
    private static final long SEED = 7;
    private static final UUID HOLDER = UUID.randomUUID();
    private static final long TIMEOUT_MILLIS = 30_000;

    private final List<Table> tables = new ArrayList<>();

    @BeforeClass
    public static void scanCards() {
        CardScanner.scan();
    }

    @After
    public void stop() {
        tables.forEach(Table::stop);
    }

    // a bot that can be told to choose otherwise
    private static class Drafter extends ComputerPlayer {

        volatile Function<List<Card>, Card> choice;
        volatile boolean builds = true;
        final AtomicInteger asked = new AtomicInteger();

        Drafter(String name) {
            super(name, RangeOfInfluence.ALL);
        }

        @Override
        public void pickCard(List<Card> cards, Deck deck, Draft draft) {
            asked.incrementAndGet();
            if (choice == null) {
                super.pickCard(cards, deck, draft);
            } else {
                Card card = choice.apply(cards);
                if (card != null) {
                    draft.addPick(getId(), card.getId(), null);
                }
            }
        }

        @Override
        public void construct(Tournament tournament, Deck deck) {
            if (!builds) {
                return;
            }
            Deck built = new Deck();
            List<Card> pool = new ArrayList<>(deck.getSideboard());
            built.getCards().addAll(pool.subList(0, 5));
            built.getSideboard().addAll(pool.subList(5, pool.size()));
            tournament.submitDeck(getId(), built);
        }
    }

    private static class Match extends FakeMatch {

        final MatchOptions options;
        volatile boolean over;

        Match(MatchOptions options) {
            this.options = options;
        }

        @Override
        public boolean hasEnded() {
            return over;
        }
    }

    // the table around a tournament, as the server is
    private static class Table {

        final TournamentImpl tournament;
        final TournamentTimeline timeline;
        final List<Drafter> drafters = new ArrayList<>();
        final List<Match> matches = Collections.synchronizedList(new ArrayList<>());
        final List<String> events = Collections.synchronizedList(new ArrayList<>());
        final Thread thread;
        volatile boolean ended;
        volatile Throwable failed;

        Table(TournamentImpl tournament, TournamentType type) {
            this.tournament = tournament;
            this.timeline = tournament.getTimeline();
            tournament.setTournamentType(type);
            for (int seat = 0; seat < SEATS; seat++) {
                Drafter drafter = new Drafter("player" + seat);
                drafters.add(drafter);
                tournament.addPlayer(drafter, PlayerType.COMPUTER_MAD);
            }
            tournament.addTableEventListener((Listener<TableEvent>) this::event);
            timeline.addListener(event -> events.add(event.getKind().toString()));
            thread = new Thread(() -> {
                try {
                    tournament.start();
                } catch (Throwable e) {
                    failed = e;
                }
            }, "tournament");
        }

        private void event(TableEvent event) {
            switch (event.getEventType()) {
                case START_DRAFT:
                    event.getDraft().setStarted();
                    break;
                case START_MULTIPLAYER_MATCH:
                    Match match = new Match(event.getMatchOptions());
                    event.getMultiplayerRound().setMatchAndTable(match, UUID.randomUUID());
                    matches.add(match);
                    break;
                case SUSPEND_MULTIPLAYER_MATCH:
                    event.getMultiplayerRound().setSavedGame(savedGame(matches.size()));
                    break;
                case END:
                    ended = true;
                    break;
            }
        }

        // holds as soon as the table decided the first line's point with this index, before the next one
        Table holdAfter(int point) {
            TimelinePosition position = new TimelinePosition(0, point + 1);
            timeline.addListener(event -> {
                if (event.getKind() == TimelineEvent.Kind.POINT_ADDED && event.getPosition().equals(position)) {
                    timeline.hold(HOLDER);
                }
            });
            return this;
        }

        Table start() {
            thread.start();
            return this;
        }

        void await(String what, BooleanSupplier condition) {
            long end = System.currentTimeMillis() + TIMEOUT_MILLIS;
            while (!condition.getAsBoolean()) {
                if (failed != null) {
                    throw new AssertionError("the tournament failed", failed);
                }
                Assert.assertTrue("waited for: " + what + ", at " + timeline.getPosition(), System.currentTimeMillis() < end);
                try {
                    Thread.sleep(5);
                } catch (InterruptedException e) {
                    throw new IllegalStateException(e);
                }
            }
        }

        void awaitHeld() {
            await("the hold", () -> timeline.getHeldBy() != null && !timeline.isSeeking());
        }

        // goes somewhere while held, and waits until the players have what is there
        void seek(int branch, int point) {
            timeline.seek(new TimelinePosition(branch, point));
            await("arriving at " + branch + "/" + point, () -> !timeline.isSeeking());
        }

        // what a player has in front of them, by name
        List<String> booster(int seat) {
            return tournament.getDraft().getPlayerSnapshot(drafters.get(seat).getId()).getBooster().stream()
                    .map(Card::getName).collect(Collectors.toList());
        }

        List<String> picks(int seat) {
            return timeline.getPicks(seat).stream().map(Card::getName).collect(Collectors.toList());
        }

        TournamentPlayer player(int seat) {
            return tournament.getPlayer(drafters.get(seat).getId());
        }

        void stop() {
            tournament.setAbort(true);
            if (tournament.getDraft() != null) {
                tournament.getDraft().setAbort(true);
            }
        }
    }

    private static String savedGame(int id) {
        List<UUID> ids = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (int seat = 0; seat < SEATS; seat++) {
            ids.add(new UUID(id, seat));
            names.add("player" + seat);
        }
        TimelineRecord record = new TimelineRecord(id, id, ids, Collections.emptySet(), null, Collections.emptyList(),
                new TimelinePosition(0, 0));
        return SavedGameJson.write(record, "test", "game", "deck", 1, names, Collections.nCopies(SEATS, false),
                Collections.nCopies(SEATS, new DeckCardLists()));
    }

    private static TournamentOptions options(LimitedOptions limitedOptions, int boosters) {
        TournamentOptions options = new TournamentOptions("test", "Free For All", true);
        limitedOptions.setNumberBoosters(boosters);
        limitedOptions.setConstructionTime(600);
        options.setLimitedOptions(limitedOptions);
        options.setTournamentSeed(SEED);
        options.setTimelineEnabled(true);
        return options;
    }

    // two boosters of fourteen or fifteen cards each
    private Table draft() {
        return draft(null);
    }

    private Table draft(String savedTournament) {
        DraftOptions draftOptions = new DraftOptions();
        draftOptions.setTiming(DraftOptions.TimingOption.REGULAR);
        TournamentOptions options = options(draftOptions, 2);
        options.setSavedTournament(savedTournament);
        TournamentImpl tournament = new BoosterDraftEliminationTournament(options);
        tournament.getSets().add(Sets.findSet("DOM"));
        tournament.getSets().add(Sets.findSet("M19"));
        Table table = new Table(tournament, new BoosterDraftEliminationTournamentType());
        tables.add(table);
        return table;
    }

    private Table sealed() {
        TournamentImpl tournament = new SealedEliminationTournament(options(new LimitedOptions(), 1));
        tournament.getSets().add(Sets.findSet("DOM"));
        Table table = new Table(tournament, new SealedEliminationTournamentType());
        tables.add(table);
        return table;
    }

    private static int picksOf(Table table, int boosterNum) {
        return (int) table.timeline.getBranch(0).getPoints().stream().filter(point -> point.getBoosterNum() == boosterNum).count();
    }

    @Test
    public void test_DraftFollowsFromItsSeed() {
        Table first = draft().start();
        Table second = draft().start();
        first.await("the game", () -> first.matches.size() == 1);
        second.await("the game", () -> second.matches.size() == 1);

        int picks = picksOf(first, 1) + picksOf(first, 2);
        Assert.assertTrue("picks in two boosters: " + picks, picks > 25);
        for (int seat = 0; seat < SEATS; seat++) {
            Assert.assertEquals(first.picks(seat), second.picks(seat));
            Assert.assertEquals(picks, first.picks(seat).size());
            Deck deck = first.player(seat).getDeck();
            Assert.assertEquals("the deck has everything they picked", picks, deck.getCards().size() + deck.getSideboard().size());
        }
        Assert.assertEquals("the same start for the game", first.matches.get(0).options.getGameSeed(), second.matches.get(0).options.getGameSeed());
        Assert.assertEquals(1, first.timeline.getBranches().size());
        Assert.assertFalse("open until the game is over", first.ended);
        first.matches.get(0).over = true;
        first.await("the end", () -> first.ended);
    }

    @Test
    public void test_BoostersGoRound() {
        Table table = draft().holdAfter(1).start();
        table.awaitHeld();
        TournamentTimeline timeline = table.timeline;
        int size = timeline.getBoosters().get(0).get(0).size();
        table.seek(0, 0);
        Assert.assertEquals(size, table.booster(0).size());
        List<List<String>> opened = new ArrayList<>();
        for (int seat = 0; seat < SEATS; seat++) {
            opened.add(table.booster(seat));
            Assert.assertEquals("nothing picked yet", 0, table.picks(seat).size());
        }
        table.seek(0, 1);
        for (int seat = 0; seat < SEATS; seat++) {
            // the first booster goes left: to the player who joined before
            int from = (seat + 1) % SEATS;
            List<String> passed = new ArrayList<>(opened.get(from));
            passed.remove(table.picks(from).get(0));
            Assert.assertEquals(passed, table.booster(seat));
        }
    }

    @Test
    public void test_SecondBoosterGoesTheOtherWay() {
        Table table = draft();
        table.holdAfter(20).start();
        table.awaitHeld();
        int first = picksOf(table, 1);
        table.seek(0, first);
        List<List<String>> opened = new ArrayList<>();
        for (int seat = 0; seat < SEATS; seat++) {
            opened.add(table.booster(seat));
        }
        table.seek(0, first + 1);
        for (int seat = 0; seat < SEATS; seat++) {
            int from = (seat + SEATS - 1) % SEATS;
            List<String> passed = new ArrayList<>(opened.get(from));
            passed.remove(table.picks(from).get(first));
            Assert.assertEquals(passed, table.booster(seat));
        }
    }

    @Test
    public void test_HeldNobodyPicks() throws InterruptedException {
        Table table = draft().holdAfter(3).start();
        table.awaitHeld();
        table.seek(0, 2);
        int asked = table.drafters.get(0).asked.get();
        Thread.sleep(300);
        Assert.assertEquals("nobody is asked", asked, table.drafters.get(0).asked.get());
        Assert.assertEquals(new TimelinePosition(0, 2), table.timeline.getPosition());
        Drafter drafter = table.drafters.get(0);
        Draft draft = table.tournament.getDraft();
        Card card = draft.getPlayerSnapshot(drafter.getId()).getBooster().get(0);
        Assert.assertNull("and nobody can pick", draft.addPick(drafter.getId(), card.getId(), null));
        for (DraftPlayer player : draft.getPlayers()) {
            Assert.assertFalse(player.isPicking());
        }
    }

    @Test
    public void test_PickingOtherwiseStartsABranch() {
        Table table = draft().holdAfter(20).start();
        table.awaitHeld();
        TournamentTimeline timeline = table.timeline;
        int first = picksOf(table, 1);
        List<String> before = table.picks(1);

        table.seek(0, 5);
        Assert.assertEquals("only what was picked before", before.subList(0, 5), table.picks(1));
        List<String> booster = table.booster(1);
        String last = before.get(5);
        // nobody is held to what they picked before: here one takes another card
        table.drafters.get(1).choice = cards -> cards.stream().filter(card -> !card.getName().equals(last)).findFirst().get();
        table.events.clear();
        timeline.release(HOLDER);
        table.await("a decision", () -> timeline.getBranches().size() == 2);
        table.drafters.get(1).choice = null;
        TimelineBranch<TournamentPoint> branch = timeline.getBranch(1);
        Assert.assertEquals(5, branch.getForkPoint());
        Assert.assertEquals(0, branch.getParentId());
        table.await("the game", () -> table.matches.size() == 1);
        Assert.assertTrue(table.events.indexOf("BRANCH_ADDED") < table.events.indexOf("POINT_ADDED"));
        Assert.assertEquals(before.subList(0, 5), table.picks(1).subList(0, 5));
        Assert.assertTrue(booster.contains(table.picks(1).get(5)));
        Assert.assertNotEquals(last, table.picks(1).get(5));
        Assert.assertEquals("the old line is still there", 21, timeline.getBranch(0).getPointCount());

        // both lines have the same boosters
        timeline.hold(HOLDER);
        table.seek(1, first);
        List<String> second = table.booster(2);
        table.seek(0, first);
        Assert.assertEquals(second, table.booster(2));
        table.seek(0, 21);
        Assert.assertEquals(before, table.picks(1));
    }

    @Test
    public void test_PickingTheSameFollowsTheLine() {
        Table table = draft().holdAfter(20).start();
        table.awaitHeld();
        table.seek(0, 5);
        table.events.clear();
        table.timeline.release(HOLDER);
        // bots take the same again: the table goes on along the line it was on, and past its end
        table.await("the game", () -> table.matches.size() == 1);
        Assert.assertEquals(1, table.timeline.getBranches().size());
        Assert.assertEquals("RELEASED", table.events.get(0));
        Assert.assertEquals(16, Collections.frequency(table.events, "MOVED"));
    }

    @Test
    public void test_BackIntoTheDraftFromDeckBuildingAndTheGame() {
        Table table = draft().start();
        TournamentTimeline timeline = table.timeline;
        table.await("the game", () -> table.matches.size() == 1);
        int picks = picksOf(table, 1) + picksOf(table, 2);
        Match game = table.matches.get(0);
        Assert.assertNull(game.options.getSavedGame());
        List<Integer> deckSizes = new ArrayList<>();
        for (int seat = 0; seat < SEATS; seat++) {
            deckSizes.add(table.player(seat).getDeck().getCards().size());
        }

        // from the game to the last pick
        timeline.hold(HOLDER);
        table.seek(0, picks - 1);
        Assert.assertEquals(1, table.booster(0).size());
        // to deck building: they have their cards, and nobody builds
        table.seek(0, picks);
        Assert.assertNull(table.tournament.getDraft());
        Assert.assertEquals(picks, table.player(0).getDeck().getSideboard().size());
        Assert.assertEquals(0, table.player(0).getDeck().getCards().size());
        Assert.assertFalse(table.player(0).isDoneConstructing());
        // and into the game again, as it was left
        table.seek(0, picks + 1);
        Assert.assertEquals(2, table.matches.size());
        Assert.assertEquals(SavedGameJson.read(savedGame(1)).timeline(), table.matches.get(1).options.getSavedGame());
        for (int seat = 0; seat < SEATS; seat++) {
            Assert.assertEquals(deckSizes.get(seat).intValue(), table.player(seat).getDeck().getCards().size());
        }

        // back once more, and play on from there: they build the same decks, so it is the same line, but a new game
        table.seek(0, picks);
        timeline.release(HOLDER);
        table.await("a game", () -> table.matches.size() == 3);
        Assert.assertEquals(1, timeline.getBranches().size());
        Assert.assertNull(table.matches.get(2).options.getSavedGame());
        Assert.assertFalse(table.ended);
        table.matches.get(2).over = true;
        table.await("the end", () -> table.ended);
    }

    @Test
    public void test_SavedAndLoaded() {
        // two lines: the second one goes on to the game, where it is saved
        Table table = draft().holdAfter(20).start();
        table.awaitHeld();
        table.seek(0, 5);
        table.drafters.get(0).choice = booster -> booster.get(booster.size() - 1);
        table.timeline.release(HOLDER);
        table.await("the game", () -> table.matches.size() == 1);
        String saved = table.tournament.save("test", savedGame(9));
        table.stop();

        Table loaded = draft(saved).start();
        loaded.await("the game", () -> loaded.matches.size() == 1);
        Assert.assertEquals(SavedGameJson.read(savedGame(9)).timeline(), loaded.matches.get(0).options.getSavedGame());
        Assert.assertEquals("nobody was asked again", 0, loaded.drafters.get(0).asked.get());
        Assert.assertEquals(table.timeline.getPosition(), loaded.timeline.getPosition());
        Assert.assertEquals(2, loaded.timeline.getBranches().size());
        for (int seat = 0; seat < SEATS; seat++) {
            Assert.assertEquals(table.picks(seat), loaded.picks(seat));
            Assert.assertEquals(table.player(seat).getDeck().getCards().size(), loaded.player(seat).getDeck().getCards().size());
        }
        Assert.assertEquals("saved again it is the same", saved, loaded.tournament.save("test", savedGame(9)));

        // back to the first line, before its last pick: everybody has the cards from there
        loaded.timeline.hold(HOLDER);
        table.timeline.seek(new TimelinePosition(0, 20));
        loaded.seek(0, 20);
        for (int seat = 0; seat < SEATS; seat++) {
            Assert.assertEquals(table.picks(seat), loaded.picks(seat));
        }
        List<List<String>> boosters = new ArrayList<>();
        for (int seat = 0; seat < SEATS; seat++) {
            boosters.add(loaded.booster(seat));
        }
        // and it goes on there, along the line it had
        loaded.timeline.release(HOLDER);
        loaded.await("the next pick", () -> loaded.timeline.getPosition().getPoint() > 20);
        TournamentPoint next = loaded.timeline.getBranch(0).getPoint(20);
        for (int seat = 0; seat < SEATS; seat++) {
            Assert.assertTrue(boosters.get(seat).contains(next.getPicks().get(seat).getName()));
        }
    }

    @Test
    public void test_LoadedWithOtherPlayersIsRefused() {
        Table table = sealed().start();
        table.await("the game", () -> table.matches.size() == 1);
        String saved = table.tournament.save("test", null);
        Table loaded = draft(saved.replace("player2", "somebody"));
        loaded.start();
        long end = System.currentTimeMillis() + TIMEOUT_MILLIS;
        while (loaded.failed == null && System.currentTimeMillis() < end) {
            Thread.yield();
        }
        Assert.assertNotNull("it doesn't begin", loaded.failed);
        Assert.assertTrue(loaded.failed.getMessage(), loaded.failed.getMessage().contains("somebody"));
    }

    @Test
    public void test_Sealed() {
        Table table = sealed().start();
        table.await("the game", () -> table.matches.size() == 1);
        int cards = table.timeline.getPool(0).size();
        Assert.assertTrue(cards >= 14);
        Set<UUID> ids = new HashSet<>();
        for (int seat = 0; seat < SEATS; seat++) {
            table.timeline.getPool(seat).forEach(card -> ids.add(card.getId()));
        }
        Assert.assertEquals("cards of their own for everybody", cards * SEATS, ids.size());
        Assert.assertEquals(1, table.timeline.getBranch(0).getPointCount());
        Assert.assertEquals(TournamentPoint.Kind.DECKS, table.timeline.getBranch(0).getPoint(0).getKind());

        table.timeline.hold(HOLDER);
        table.seek(0, 0);
        Assert.assertEquals(cards, table.player(2).getDeck().getSideboard().size());
        table.timeline.release(HOLDER);
        table.await("a game", () -> table.matches.size() == 2);
        Assert.assertEquals(1, table.timeline.getBranches().size());
    }

    @Test
    public void test_DecksAreTakenOnlyWhileTheyAreBuilt() {
        Table table = sealed();
        Drafter drafter = table.drafters.get(0);
        drafter.builds = false;
        table.start();
        table.await("deck building", table.tournament::isConstructing);
        Deck first = new Deck();
        first.getCards().addAll(table.timeline.getPool(0).subList(0, 5));
        table.tournament.submitDeck(drafter.getId(), first);
        table.await("the game", () -> table.matches.size() == 1);
        Assert.assertFalse(table.tournament.isConstructing());

        table.timeline.hold(HOLDER);
        table.seek(0, 0);
        table.tournament.submitDeck(drafter.getId(), first);
        Assert.assertFalse("not while it is held", table.player(0).isDoneConstructing());

        // another deck after going back, also with cards that are not from the pool (as basic lands)
        table.timeline.release(HOLDER);
        table.await("deck building again", table.tournament::isConstructing);
        Deck second = new Deck();
        second.getCards().addAll(Sets.findSet("M19").createBooster());
        table.tournament.submitDeck(drafter.getId(), second);
        table.await("the other game", () -> table.matches.size() == 2);
        Assert.assertEquals(new TimelinePosition(1, 1), table.timeline.getPosition());
        Assert.assertEquals(second.getCards().size(), table.player(0).getDeck().getCards().size());
    }

    @Test
    public void test_PlayersHearOfAChangeBeforeTheyGetTheirCards() {
        Table table = sealed().start();
        table.await("the game", () -> table.matches.size() == 1);
        List<String> told = Collections.synchronizedList(new ArrayList<>());
        table.timeline.addListener(event -> {
            try {
                Thread.sleep(200); // the tournament's thread is faster than that
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
            told.add(event.getKind().toString());
        });
        table.tournament.addTableEventListener((Listener<TableEvent>) event -> {
            if (event.getEventType() == TableEvent.EventType.CONSTRUCT) {
                told.add("CONSTRUCT");
            }
        });
        table.timeline.hold(HOLDER);
        table.seek(0, 0);
        table.timeline.release(HOLDER);
        table.await("a game", () -> table.matches.size() == 2);
        Assert.assertTrue(told.toString(), told.indexOf("HELD") < told.indexOf("SEEK_STARTED"));
        Assert.assertTrue(told.toString(), told.indexOf("SEEK_STARTED") < told.indexOf("SEEK_DONE"));
        Assert.assertTrue(told.toString(), told.indexOf("SEEK_DONE") < told.indexOf("RELEASED"));
        Assert.assertTrue(told.toString(), told.indexOf("RELEASED") < told.lastIndexOf("CONSTRUCT"));
    }

    @Test
    public void test_PickTime() {
        Map<Integer, Integer> times = new LinkedHashMap<>();
        for (Integer pickTimeout : new Integer[]{null, 40, 0}) {
            Table table = draft();
            // the last seat is the only one with a time left: bots pick at once
            ((DraftOptions) table.tournament.getOptions().getLimitedOptions()).setPickTimeout(pickTimeout);
            table.drafters.get(SEATS - 1).choice = booster -> null;
            table.start();
            table.await("the draft", () -> table.drafters.get(SEATS - 1).asked.get() > 0);
            times.put(pickTimeout, table.tournament.getDraft().getPickTimeout(table.drafters.get(0).getId()));
        }
        Assert.assertEquals("timing option, first pick", 113, times.get(null).intValue());
        Assert.assertEquals("own time", 40, times.get(40).intValue());
        Assert.assertEquals("unlimited", 0, times.get(0).intValue());
    }

    @Test
    public void test_WrongPositionsAreRefused() {
        Table table = draft().holdAfter(3).start();
        table.awaitHeld();
        for (TimelinePosition wrong : new TimelinePosition[]{new TimelinePosition(0, -1), new TimelinePosition(0, 5), new TimelinePosition(1, 0)}) {
            try {
                table.timeline.seek(wrong);
                Assert.fail("went to " + wrong);
            } catch (IllegalArgumentException expected) {
                Assert.assertEquals(new TimelinePosition(0, 4), table.timeline.getPosition());
            }
        }
    }

    @Test
    public void test_RichManDraftHasTheSameBoostersAgain() {
        DraftOptions draftOptions = new DraftOptions();
        draftOptions.setTiming(DraftOptions.TimingOption.REGULAR);
        TournamentImpl tournament = new RichManDraftEliminationTournament(options(draftOptions, 3));
        tournament.getSets().add(Sets.findSet("DOM"));
        Table table = new Table(tournament, new RichManDraftEliminationTournamentType());
        tables.add(table);
        table.holdAfter(3).start();
        table.awaitHeld();
        table.seek(0, 2);
        List<String> booster = table.booster(1);
        table.seek(0, 1);
        Assert.assertNotEquals(booster, table.booster(1));
        table.seek(0, 2);
        Assert.assertEquals(booster, table.booster(1));
        table.timeline.release(HOLDER);
        table.await("the game", () -> table.matches.size() == 1);
        Assert.assertEquals(1, table.timeline.getBranches().size());
        Assert.assertEquals(36, table.picks(0).size());
    }
}
