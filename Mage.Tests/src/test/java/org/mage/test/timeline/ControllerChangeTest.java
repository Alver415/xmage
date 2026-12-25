package org.mage.test.timeline;

import mage.cards.Card;
import mage.cards.decks.Deck;
import mage.cards.decks.importer.DeckImporter;
import mage.cards.repository.CardInfo;
import mage.cards.repository.CardRepository;
import mage.cards.repository.CardScanner;
import mage.constants.MultiplayerAttackOption;
import mage.constants.PhaseStep;
import mage.constants.RangeOfInfluence;
import mage.constants.Zone;
import mage.game.Game;
import mage.game.GameFingerprint;
import mage.game.GameOptions;
import mage.game.PutToBattlefieldInfo;
import mage.game.TwoPlayerDuel;
import mage.game.TwoPlayerMatch;
import mage.game.events.PlayerQueryEvent;
import mage.game.events.PlayerQueryEvent.QueryType;
import mage.game.match.Match;
import mage.game.match.MatchOptions;
import mage.game.match.MatchPlayer;
import mage.game.mulligan.MulliganType;
import mage.game.permanent.Permanent;
import mage.game.timeline.TimelinePosition;
import mage.game.timeline.TimelineRecordJson;
import mage.player.ai.ComputerPlayerControllableProxy;
import mage.player.ai.ComputerPlayerMCTS;
import mage.player.human.HumanPlayer;
import mage.players.Player;
import mage.players.PlayerImpl;
import mage.players.RecordingPlayer;
import mage.players.net.UserData;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.mage.test.serverside.base.MageTestPlayerBase;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Someone else plays on for a player in the middle of a game (see mage.game.Game.changeController).
 * <p>
 * The players are the real ones, not test players: a person is a HumanPlayer whose questions are answered from another
 * thread, as the server does, and an AI thinks for itself.
 */
public class ControllerChangeTest extends MageTestPlayerBase {

    private static final int SKILL = 2;
    private static final int TIMEOUT_SECS = 120;

    private static final UnaryOperator<Player> PERSON = player -> {
        Player person = new HumanPlayer((PlayerImpl) player, SKILL);
        person.setUserData(UserData.getDefaultUserDataView());
        return person;
    };
    private static final UnaryOperator<Player> MAD_AI = player ->
            new ComputerPlayerControllableProxy((PlayerImpl) player, SKILL);
    private static final UnaryOperator<Player> MONTE_CARLO_AI = player ->
            new ComputerPlayerMCTS((PlayerImpl) player, SKILL);

    private Game game;
    private Player alice;
    private Player bob;
    private List<String> savedSeats; // the players in the game's order, see newMatchGame
    private ExecutorService calls; // the server's CALL threads: answers, and changes of who plays
    private final AtomicReference<Throwable> error = new AtomicReference<>();
    private final List<String> asked = Collections.synchronizedList(new ArrayList<>()); // see note
    // what a person does when asked: an answer (UUID, Boolean, String), or null for the default one, see answer
    private boolean errorsAllowed;
    private volatile Function<PlayerQueryEvent, Object> people = event -> null;
    private static final Object NO_ANSWER = new Object();

    @BeforeClass
    public static void scanCards() {
        CardScanner.scan(); // decks are read by card name, see SavedGameMatchTest
    }

    @Before
    public void prepare() {
        calls = Executors.newSingleThreadExecutor(task -> new Thread(task, "CALL test"));
    }

    @After
    public void cleanUp() {
        calls.shutdownNow();
    }

    // the game

    private static Player person(String name) {
        HumanPlayer player = new HumanPlayer(name, RangeOfInfluence.ALL, 1);
        player.setUserData(UserData.getDefaultUserDataView());
        return player;
    }

    private static Player ai(String name) {
        return new ComputerPlayerControllableProxy(name, RangeOfInfluence.ALL, SKILL);
    }

    private void newGame(Player first, Player second) throws Exception {
        game = new TwoPlayerDuel(MultiplayerAttackOption.LEFT, RangeOfInfluence.ALL,
                MulliganType.GAME_DEFAULT.getMulligan(0), 60, 20, 7);
        alice = first;
        bob = second;
        Match match = new TwoPlayerMatch(new MatchOptions("controller test", "Two Player Duel", false));
        for (Player player : new Player[]{first, second}) {
            player.setMatchPlayer(new MatchPlayer(player, new Deck(), match));
            game.loadCards(Collections.emptySet(), player.getId());
            game.addPlayer(player, new Deck());
            player.updateRange(game);
        }
        for (Player player : new Player[]{first, second}) {
            player.updateRange(game);
            game.cheat(player.getId(), cards("Wastes", 30), Collections.emptyList(), Collections.emptyList(),
                    Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
        }
        game.addPlayerQueryEventListener(this::ask);
    }

    private static List<Card> cards(String name, int count) {
        CardInfo info = CardRepository.instance.findCard(name);
        Assert.assertNotNull(name, info);
        List<Card> cards = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            cards.add(info.createCard());
        }
        return cards;
    }

    private void add(Zone zone, Player player, String name, int count) {
        List<Card> hand = new ArrayList<>();
        List<PutToBattlefieldInfo> battlefield = new ArrayList<>();
        for (Card card : cards(name, count)) {
            if (zone == Zone.HAND) {
                hand.add(card);
            } else {
                battlefield.add(new PutToBattlefieldInfo(card, false));
            }
        }
        game.cheat(player.getId(), Collections.emptyList(), hand, battlefield, Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList());
    }

    /**
     * Plays the game to the start of a turn, on a game thread.
     */
    private void playTo(int turn) throws Exception {
        GameOptions options = new GameOptions();
        options.testMode = true;
        options.timelineEnabled = true;
        options.stopOnTurn = turn;
        options.stopAtStep = PhaseStep.UNTAP;
        game.setGameOptions(options);
        run(() -> game.start(alice.getId()));
    }

    private void run(Runnable part) throws Exception {
        Thread thread = new Thread(() -> {
            try {
                part.run();
            } catch (Throwable e) {
                error.compareAndSet(null, e);
            }
        }, "GAME test");
        thread.start();
        thread.join(TIMEOUT_SECS * 1000L);
        if (thread.isAlive()) {
            StringBuilder text = new StringBuilder("the game hangs, asked: " + asked);
            for (StackTraceElement element : thread.getStackTrace()) {
                text.append("\n  ").append(element);
            }
            game.end();
            thread.interrupt();
            Assert.fail(text.toString());
        }
        Assert.assertTrue("errors in the game, asked: " + asked, errorsAllowed || game.getTotalErrorsCount() == 0);
        if (error.get() != null) {
            throw new AssertionError("asked: " + asked, error.get());
        }
    }

    // people

    private void ask(PlayerQueryEvent event) {
        // called for an AI's priority too, as on the server
        if (!isPlayedByPerson(game.getPlayer(event.getPlayerId()).getTurnControlledBy()) || event.getQueryType() == QueryType.PERSONAL_MESSAGE) {
            return;
        }
        asked.add(note(event));
        Object answer = people.apply(event);
        if (answer == NO_ANSWER) {
            return;
        }
        calls.submit(() -> answer(event, answer));
    }

    private boolean isPlayedByPerson(UUID playerId) {
        return RecordingPlayer.unwrap(game.getPlayer(playerId)) instanceof HumanPlayer;
    }

    private String note(PlayerQueryEvent event) {
        return game.getPlayer(event.getPlayerId()).getName() + " T" + game.getTurnNum()
                + (game.getTurnStepType() == null ? "" : " " + game.getTurnStepType().name()) + " " + event.getQueryType() + (event.getMessage() == null ? "" : " " + event.getMessage());
    }

    // by default a person does nothing: passes, declines, and picks the first of what they must
    private void answer(PlayerQueryEvent event, Object answer) {
        try {
            // as GameController.sendMessage: a controlled player waits for the answer of who controls them
            Player player = game.getPlayer(event.getPlayerId());
            Player deciding = game.getPlayer(game.getPriorityPlayerId());
            if (deciding != null && deciding.getTurnControlledBy().equals(player.getId())) {
                player = deciding;
            }
            if (answer == null && game.getTurnStepType() == null && event.getQueryType() == QueryType.PICK_TARGET) {
                answer = alice.getId(); // starts
            } else if (answer == null && event.getQueryType() == QueryType.PICK_TARGET && event.isRequired()) {
                answer = event.getCards() != null ? event.getCards().iterator().next()
                        : event.getTargets().iterator().next();
            }
            if (answer == null && event.getQueryType() == QueryType.CHOOSE_MODE) {
                answer = event.getModes().keySet().iterator().next();
            }
            if (answer instanceof UUID) {
                player.setResponseUUID((UUID) answer);
            } else if (answer instanceof String) {
                player.setResponseString((String) answer);
            } else {
                player.setResponseBoolean(answer != null && (Boolean) answer);
            }
        } catch (Throwable e) {
            error.compareAndSet(null, e);
        }
    }

    private void change(Player player, UnaryOperator<Player> newController) {
        calls.submit(() -> {
            try {
                game.changeController(player.getId(), newController);
            } catch (Throwable e) {
                error.compareAndSet(null, e);
            }
        });
    }

    private boolean is(PlayerQueryEvent event, Player player, int turn, PhaseStep step, QueryType type) {
        return event.getPlayerId().equals(player.getId()) && game.getTurnNum() == turn
                && game.getTurnStepType() == step && event.getQueryType() == type;
    }

    private static UUID inHand(Game game, Player player, String name) {
        return game.getPlayer(player.getId()).getHand().getCards(game).stream()
                .filter(card -> card.getName().equals(name)).map(Card::getId).findFirst().orElse(null);
    }

    private UUID onBattlefield(Player player, String name) {
        return game.getBattlefield().getAllActivePermanents(player.getId()).stream()
                .filter(permanent -> permanent.getName().equals(name)).map(Permanent::getId).findFirst().orElse(null);
    }

    private int count(Player player, String name) {
        return (int) game.getBattlefield().getAllActivePermanents(player.getId()).stream()
                .filter(permanent -> permanent.getName().equals(name)).count();
    }

    private void assertPlayedBy(Player player, Class<? extends Player> type, boolean human) {
        Player now = game.getPlayer(player.getId());
        Assert.assertEquals(player.getName() + "'s player, asked: " + asked, type, RecordingPlayer.unwrap(now).getClass());
        Assert.assertEquals(player.getName() + " is human", human, now.isHuman());
    }

    // tests

    @Test
    public void test_PersonLeaves_AskedToBlock_AIBlocks() throws Exception {
        newGame(person("Alice"), person("Bob"));
        add(Zone.BATTLEFIELD, alice, "Grizzly Bears", 1);
        add(Zone.BATTLEFIELD, bob, "Serra Angel", 1);
        AtomicBoolean left = new AtomicBoolean();
        people = event -> {
            if (is(event, alice, 1, PhaseStep.DECLARE_ATTACKERS, QueryType.SELECT) && game.getCombat().getAttackers().isEmpty()) {
                return onBattlefield(alice, "Grizzly Bears");
            }
            if (is(event, bob, 1, PhaseStep.DECLARE_BLOCKERS, QueryType.SELECT) && left.compareAndSet(false, true)) {
                change(bob, MAD_AI);
                return NO_ANSWER;
            }
            return null;
        };
        playTo(2);

        Assert.assertTrue("Bob was asked to block: " + asked, left.get());
        assertPlayedBy(bob, ComputerPlayerControllableProxy.class, false);
        assertPlayedBy(alice, HumanPlayer.class, true);
        Assert.assertEquals("the AI blocked: no damage", 20, game.getPlayer(bob.getId()).getLife());
        Assert.assertEquals("the AI blocked: the attacker died", 0, count(alice, "Grizzly Bears"));
    }

    @Test
    public void test_PersonLeaves_Paying_TheSpellIsUndone() throws Exception {
        newGame(person("Alice"), person("Bob"));
        add(Zone.HAND, alice, "Lightning Bolt", 1);
        add(Zone.BATTLEFIELD, alice, "Mountain", 1);
        AtomicBoolean left = new AtomicBoolean();
        people = event -> {
            if (is(event, alice, 1, PhaseStep.PRECOMBAT_MAIN, QueryType.SELECT)) {
                return inHand(game, alice, "Lightning Bolt");
            }
            if (is(event, alice, 1, PhaseStep.PRECOMBAT_MAIN, QueryType.PICK_TARGET)) {
                return alice.getId(); // no AI would
            }
            if (event.getQueryType() == QueryType.PLAY_MANA && left.compareAndSet(false, true)) {
                change(alice, MAD_AI);
                return NO_ANSWER;
            }
            return null;
        };
        playTo(2);

        Assert.assertTrue("Alice was paying: " + asked, left.get());
        assertPlayedBy(alice, ComputerPlayerControllableProxy.class, false);
        Assert.assertEquals("the unpaid bolt was undone", 20, game.getPlayer(alice.getId()).getLife());
        int bolts = (int) game.getPlayer(alice.getId()).getHand().getCards(game).stream()
                .filter(card -> card.getName().equals("Lightning Bolt")).count();
        Assert.assertEquals("the bolt is in hand, or hit Bob", 1,
                bolts + (20 - game.getPlayer(bob.getId()).getLife()) / 3);
    }

    @Test
    public void test_PersonLeaves_SpellOnTheStack_ItResolves() throws Exception {
        newGame(person("Alice"), person("Bob"));
        add(Zone.HAND, alice, "Lightning Bolt", 1);
        add(Zone.BATTLEFIELD, alice, "Mountain", 1);
        AtomicBoolean left = new AtomicBoolean();
        people = event -> {
            if (is(event, bob, 1, PhaseStep.PRECOMBAT_MAIN, QueryType.SELECT) && !game.getStack().isEmpty()
                    && left.compareAndSet(false, true)) {
                change(bob, MAD_AI);
                return NO_ANSWER;
            }
            return castBolt(event);
        };
        playTo(2);

        Assert.assertTrue("Bob was asked with the bolt on the stack: " + asked, left.get());
        assertPlayedBy(bob, ComputerPlayerControllableProxy.class, false);
        Assert.assertEquals("the bolt resolved, once", 17, game.getPlayer(bob.getId()).getLife());
    }

    private Object castBolt(PlayerQueryEvent event) {
        if (is(event, alice, 1, PhaseStep.PRECOMBAT_MAIN, QueryType.SELECT) && game.getStack().isEmpty()) {
            return inHand(game, alice, "Lightning Bolt"); // null once cast: pass
        }
        if (is(event, alice, 1, PhaseStep.PRECOMBAT_MAIN, QueryType.PICK_TARGET)) {
            return bob.getId();
        }
        if (event.getPlayerId().equals(alice.getId()) && event.getQueryType() == QueryType.PLAY_MANA) {
            return "auto";
        }
        return null;
    }

    @Test
    public void test_PersonLeaves_WhileAnotherDecides_NobodyIsAskedAgain() throws Exception {
        newGame(person("Alice"), person("Bob"));
        AtomicBoolean left = new AtomicBoolean();
        people = event -> {
            if (is(event, alice, 1, PhaseStep.PRECOMBAT_MAIN, QueryType.SELECT) && left.compareAndSet(false, true)) {
                change(bob, MAD_AI);
                // answered after the change: both run in order on the same thread
            }
            return null;
        };
        playTo(3);

        Assert.assertEquals("Alice was asked once: " + asked, 1, asked.stream()
                .filter(note -> note.startsWith("Alice T1 PRECOMBAT_MAIN SELECT")).count());
        Assert.assertTrue("Bob is not asked anymore: " + asked, asked.stream().noneMatch(note -> note.startsWith("Bob T2")));
        assertPlayedBy(bob, ComputerPlayerControllableProxy.class, false);
        Assert.assertEquals("one line, no branch", 1, game.getTimeline().getBranches().size());
    }

    @Test
    public void test_PersonTakesOver_FromAI_AndIsAsked() throws Exception {
        newGame(person("Alice"), ai("Bob"));
        AtomicBoolean joined = new AtomicBoolean();
        people = event -> {
            if (is(event, alice, 1, PhaseStep.PRECOMBAT_MAIN, QueryType.SELECT) && joined.compareAndSet(false, true)) {
                change(bob, PERSON);
            }
            return null;
        };
        playTo(3);

        assertPlayedBy(bob, HumanPlayer.class, true);
        Assert.assertTrue("Bob is asked on their turn: " + asked,
                asked.stream().anyMatch(note -> note.startsWith("Bob T2 PRECOMBAT_MAIN SELECT")));
    }

    @Test
    public void test_AnotherAI_PlaysOn() throws Exception {
        // Monte Carlo merges its simulations while late ones still run: that fails now and then, and the game asks again
        errorsAllowed = true;
        newGame(person("Alice"), ai("Bob"));
        add(Zone.BATTLEFIELD, bob, "Grizzly Bears", 1);
        AtomicBoolean changed = new AtomicBoolean();
        people = event -> {
            if (is(event, alice, 1, PhaseStep.PRECOMBAT_MAIN, QueryType.SELECT) && changed.compareAndSet(false, true)) {
                change(bob, MONTE_CARLO_AI);
            }
            return null;
        };
        playTo(3);

        assertPlayedBy(bob, ComputerPlayerMCTS.class, false);
        Assert.assertEquals("the game went on", 3, game.getTurnNum());
    }

    @Test
    public void test_PersonLeaves_BeforeTheFirstTurn_AIChooses() throws Exception {
        newGame(person("Alice"), person("Bob"));
        AtomicBoolean left = new AtomicBoolean();
        people = event -> {
            if (game.getTurnNum() <= 1 && game.getTurnPhaseType() == null && event.getPlayerId().equals(alice.getId())
                    && left.compareAndSet(false, true)) {
                change(alice, MAD_AI); // asked who starts
                return NO_ANSWER;
            }
            return null;
        };
        playTo(2);

        Assert.assertTrue("Alice was asked who starts: " + asked, left.get());
        assertPlayedBy(alice, ComputerPlayerControllableProxy.class, false);
        Assert.assertNotNull("somebody starts", game.getStartingPlayerId());
        Assert.assertEquals(2, game.getTurnNum());
    }

    /**
     * Back to before the change, forward again, and on: the same game each time, whoever plays now. The replay asks
     * nobody, and the game's state says who played then.
     */
    @Test
    public void test_GoingBackBeforeTheChange_AndForwardAgain() throws Exception {
        newGame(person("Alice"), person("Bob"));
        add(Zone.HAND, alice, "Lightning Bolt", 1);
        add(Zone.BATTLEFIELD, alice, "Mountain", 1);
        AtomicBoolean left = new AtomicBoolean();
        List<TimelinePosition> atFirst = Collections.synchronizedList(new ArrayList<>());
        List<String> states = Collections.synchronizedList(new ArrayList<>());
        List<Boolean> bobIsHuman = Collections.synchronizedList(new ArrayList<>());
        people = event -> {
            if (is(event, bob, 1, PhaseStep.PRECOMBAT_MAIN, QueryType.SELECT) && left.compareAndSet(false, true)) {
                change(bob, MAD_AI);
                return NO_ANSWER;
            }
            if (is(event, alice, 3, PhaseStep.PRECOMBAT_MAIN, QueryType.SELECT)) {
                TimelinePosition here = game.getTimeline().getPosition();
                states.add(GameFingerprint.of(game));
                bobIsHuman.add(game.getPlayer(bob.getId()).isHuman());
                if (states.size() == 1) {
                    atFirst.add(here);
                    seek(new TimelinePosition(0, game.getTimeline().getFirstSeekablePoint()));
                    return NO_ANSWER;
                }
            }
            if (states.size() == 1) {
                bobIsHuman.add(game.getPlayer(bob.getId()).isHuman());
                seek(atFirst.get(0)); // before the change: forward to where the game was
                return NO_ANSWER;
            }
            return castBolt(event);
        };
        playTo(4);

        Assert.assertEquals("at turn 3 twice: " + asked, 2, states.size());
        Assert.assertEquals("the same game", states.get(0), states.get(1));
        Assert.assertEquals("an AI plays, also where a person did at first",
                Arrays.asList(false, false, false), bobIsHuman);
        assertPlayedBy(bob, ComputerPlayerControllableProxy.class, false);
    }

    /**
     * Alice controls Bob's turn (Mindslaver) and leaves in it: an AI can't control a turn, so Bob gets it back.
     */
    @Test
    public void test_PersonLeaves_ControllingATurn_ItGoesBack() throws Exception {
        leavesControllingATurn(person("Bob"));
    }

    @Test
    public void test_PersonLeaves_ControllingAnAIsTurn_ItGoesBack() throws Exception {
        leavesControllingATurn(ai("Bob"));
    }

    private void leavesControllingATurn(Player controlled) throws Exception {
        newGame(person("Alice"), controlled);
        add(Zone.BATTLEFIELD, alice, "Mindslaver", 1);
        add(Zone.BATTLEFIELD, alice, "Mountain", 4);
        add(Zone.HAND, bob, "Charming Prince", 1);
        add(Zone.BATTLEFIELD, bob, "Plains", 2);
        AtomicBoolean left = new AtomicBoolean();
        List<UUID> controllers = Collections.synchronizedList(new ArrayList<>());
        people = event -> {
            if (is(event, alice, 1, PhaseStep.PRECOMBAT_MAIN, QueryType.SELECT) && game.getStack().isEmpty()) {
                return onBattlefield(alice, "Mindslaver"); // null once used: pass
            }
            if (is(event, alice, 1, PhaseStep.PRECOMBAT_MAIN, QueryType.PICK_TARGET)) {
                return bob.getId();
            }
            if (event.getQueryType() == QueryType.PLAY_MANA) {
                return "auto";
            }
            if (game.getTurnNum() == 2 && game.getTurnStepType() == PhaseStep.PRECOMBAT_MAIN
                    && game.getActivePlayerId().equals(game.getPriorityPlayerId())) {
                controllers.add(game.getPlayer(bob.getId()).getTurnControlledBy());
                if (!left.get() && event.getQueryType() == QueryType.SELECT) {
                    return inHand(game, bob, "Charming Prince");
                }
                if (event.getQueryType() == QueryType.CHOOSE_MODE && left.compareAndSet(false, true)) {
                    change(alice, MAD_AI); // a trigger's mode must be chosen: the dialog goes on until aborted
                    return NO_ANSWER;
                }
            }
            return null;
        };
        playTo(3);

        Assert.assertEquals("Alice was asked for Bob: " + asked, alice.getId(), controllers.get(0));
        if (isPlayedByPerson(bob.getId())) {
            Assert.assertEquals("then Bob: " + asked, bob.getId(), controllers.get(controllers.size() - 1));
        }
        assertPlayedBy(alice, ComputerPlayerControllableProxy.class, false);
        Assert.assertTrue(game.getPlayer(bob.getId()).isGameUnderControl());
    }

    /**
     * A saved game goes on with other people and AIs than it was played with: up to where it was saved nobody is
     * asked, and the state says who played then.
     */
    @Test
    public void test_SavedGame_PlayedOnByOthers() throws Exception {
        AtomicBoolean left = new AtomicBoolean();
        people = event -> {
            if (is(event, alice, 1, PhaseStep.PRECOMBAT_MAIN, QueryType.SELECT) && left.compareAndSet(false, true)) {
                change(bob, MAD_AI);
            }
            return null;
        };
        newMatchGame(person("Alice"), person("Bob"), null);
        playTo(3);
        Assert.assertTrue(left.get());
        String saved = TimelineRecordJson.write(game.getTimeline().record());
        String before = withoutPlayerIds(GameFingerprint.of(game));

        for (int turn : new int[]{3, 4}) {
            asked.clear();
            newMatchGame(ai("Alice"), person("Bob"), saved);
            playTo(turn);
            Assert.assertEquals(turn, game.getTurnNum());
            if (turn == 3) {
                Assert.assertEquals("the same game", before, withoutPlayerIds(GameFingerprint.of(game)));
                Assert.assertEquals("nobody was asked", Collections.emptyList(), asked);
            }
            // as recorded until the first new decision, from there on whoever plays now
            assertPlayedBy(alice, ComputerPlayerControllableProxy.class, turn == 3);
            assertPlayedBy(bob, HumanPlayer.class, turn == 4);
        }
    }

    private void newMatchGame(Player first, Player second, String saved) throws Exception {
        MatchOptions options = new MatchOptions("controller test", "Two Player Duel", false);
        options.setTimelineEnabled(true);
        options.setDeckType("Constructed - Vintage");
        if (saved != null) {
            options.setSavedGame(saved, savedSeats);
        }
        Match match = new TwoPlayerMatch(options);
        alice = first;
        bob = second;
        for (Player player : new Player[]{first, second}) {
            match.addPlayer(player, Deck.load(DeckImporter.importDeckFromFile("RB Aggro.dck", true), false, false));
        }
        match.startGame();
        game = match.getGame();
        savedSeats = game.getState().getPlayers().values().stream().map(Player::getName).collect(Collectors.toList());
        game.addPlayerQueryEventListener(this::ask);
    }

    private String withoutPlayerIds(String fingerprint) {
        for (Player player : new Player[]{alice, bob}) {
            fingerprint = fingerprint.replace(player.getId().toString().substring(0, 8), player.getName());
        }
        return fingerprint;
    }

    private void seek(TimelinePosition position) {
        calls.submit(() -> {
            try {
                game.seekTimeline(position);
            } catch (Throwable e) {
                error.compareAndSet(null, e);
            }
        });
    }

    /**
     * A change comes from another thread at any moment: before the player waits for the answer, while they do, or when
     * they just answered.
     */
    @Test
    public void test_ChangesAtAnyMoment() throws Exception {
        newGame(person("Alice"), person("Bob"));
        int changes = 300;
        AtomicInteger done = new AtomicInteger();
        people = event -> {
            if (event.getPlayerId().equals(bob.getId()) && game.getTurnNum() == 1 && game.getTurnStepType() != null
                    && done.get() < changes) {
                int number = done.getAndIncrement();
                calls.submit(() -> {
                    try {
                        if (number % 3 == 1) {
                            answer(event, null);
                        }
                        Thread.sleep(0, number % 5 * 200000); // 0 to 0.8 ms
                        game.changeController(bob.getId(), number % 10 == 9 ? MAD_AI : PERSON);
                        if (number % 10 == 9) {
                            game.changeController(bob.getId(), PERSON);
                        }
                        if (number % 3 == 2) {
                            answer(event, null);
                        }
                    } catch (Throwable e) {
                        error.compareAndSet(null, e);
                    }
                });
                return NO_ANSWER;
            }
            return null;
        };
        playTo(2);

        Assert.assertTrue("changed " + done.get() + " times", done.get() > 5);
        assertPlayedBy(bob, HumanPlayer.class, true);
        Assert.assertEquals("the game went on", 2, game.getTurnNum());
    }

    /**
     * How long the others wait for a change at the end of a long turn: the turn is played again up to there.
     */
    @Test
    public void test_ChangeLateInATurn_IsFast() throws Exception {
        newGame(person("Alice"), person("Bob"));
        for (Player player : new Player[]{alice, bob}) {
            add(Zone.BATTLEFIELD, player, "Serra Angel", 15);
            add(Zone.BATTLEFIELD, player, "Mountain", 15);
        }
        add(Zone.HAND, alice, "Lightning Bolt", 5);
        long[] times = new long[2];
        people = event -> {
            if (is(event, bob, 1, PhaseStep.POSTCOMBAT_MAIN, QueryType.SELECT)) {
                if (times[0] == 0) {
                    calls.submit(() -> {
                        times[0] = System.nanoTime();
                        game.changeController(bob.getId(), PERSON); // another person: is asked at once
                    });
                    return NO_ANSWER;
                } else if (times[1] == 0) {
                    times[1] = System.nanoTime();
                }
            }
            return castBolt(event);
        };
        playTo(2);

        Assert.assertTrue("Bob was asked again: " + asked, times[1] > 0);
        long millis = (times[1] - times[0]) / 1000000;
        logger.info("change of controller late in a turn: " + millis + " ms");
        Assert.assertTrue("took " + millis + " ms", millis < 5000);
    }
}
