package mage.game.tournament;

import mage.cards.Card;
import mage.cards.ExpansionSet;
import mage.cards.decks.Deck;
import mage.cards.decks.DeckCardLists;
import mage.constants.MultiplayerAttackOption;
import mage.constants.TournamentPlayerState;
import mage.game.GameException;
import mage.game.draft.Draft;
import mage.game.draft.DraftPlayer;
import mage.game.events.*;
import mage.game.events.TableEvent.EventType;
import mage.game.jumpstart.JumpstartPoolGenerator;
import mage.game.match.Match;
import mage.game.match.MatchOptions;
import mage.game.match.MatchPlayer;
import mage.game.result.ResultProtos.*;
import mage.game.timeline.SavedGameJson;
import mage.game.timeline.SavedTournamentJson;
import mage.game.timeline.TimelinePosition;
import mage.game.timeline.TournamentPoint;
import mage.game.timeline.TournamentTimeline;
import mage.players.Player;
import mage.players.PlayerType;
import mage.util.ObjectIds;
import mage.util.RandomUtil;
import org.apache.log4j.Logger;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 *
 * @author BetaSteward_at_googlemail.com
 */
public abstract class TournamentImpl implements Tournament {

    private static final Logger logger = Logger.getLogger(TournamentImpl.class);

    protected UUID id = UUID.randomUUID();
    protected UUID tableId = null; // assign on table create
    protected List<Round> rounds = new CopyOnWriteArrayList<>();
    protected volatile Map<UUID, TournamentPlayer> players = new LinkedHashMap<>(); // in seat order: they joined in it
    protected TournamentOptions options;
    protected TournamentType tournamentType;
    protected List<ExpansionSet> sets = new ArrayList<>();
    protected String setsInfoShort;

    protected TableEventSource tableEventSource = new TableEventSource();
    protected PlayerQueryEventSource playerQueryEventSource = new PlayerQueryEventSource();

    protected Date startTime;
    protected Date endTime;
    protected Date stepStartTime;
    protected volatile boolean abort;
    protected String tournamentState;
    protected volatile Draft draft;

    protected final TournamentTimeline timeline;
    private int constructingSince = -1; // the timeline's changes when deck building began, -1: nobody builds; under its lock
    private final SavedTournamentJson saved; // see TournamentOptions.setSavedTournament
    private final Map<TimelinePosition, String> savedGames = new ConcurrentHashMap<>(); // games the tournament left, see MultiplayerRound.setSavedGame

    protected TournamentImpl(TournamentOptions options) {
        this.options = options;
        startTime = new Date(); // will be overwritten again as the tournament really starts
        abort = false;
        saved = options.getSavedTournament() == null ? null : SavedTournamentJson.read(options.getSavedTournament());
        timeline = new TournamentTimeline(saved != null ? saved.seed()
                : options.getTournamentSeed() != null ? options.getTournamentSeed() : RandomUtil.newGameSeed());
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public void addPlayer(Player player, PlayerType playerType) {
        players.put(player.getId(), new TournamentPlayer(player, playerType));
    }

    @Override
    public void removePlayer(UUID playerId) {
        players.remove(playerId);
    }

    @Override
    public void replacePlayer(UUID playerId, Player newPlayer, PlayerType playerType) {
        // a new map: other threads can be going through the players
        Map<UUID, TournamentPlayer> newPlayers = new LinkedHashMap<>();
        for (Map.Entry<UUID, TournamentPlayer> entry : players.entrySet()) {
            if (entry.getKey().equals(playerId)) {
                TournamentPlayer replacement = new TournamentPlayer(newPlayer, playerType);
                replacement.setState(entry.getValue().getState());
                replacement.setReplacedTournamentPlayer(entry.getValue());
                newPlayers.put(newPlayer.getId(), replacement);
            } else {
                newPlayers.put(entry.getKey(), entry.getValue());
            }
        }
        players = newPlayers;
    }

    @Override
    public TournamentPlayer getPlayer(UUID playerId) {
        return players.get(playerId);
    }

    @Override
    public void autoSubmit(UUID playerId, Deck deck) {
        submitDeck(playerId, deck);
    }

    @Override
    public TournamentOptions getOptions() {
        return options;
    }

    @Override
    public Collection<TournamentPlayer> getPlayers() {
        return players.values();
    }

    @Override
    public int getNumberRounds() {
        return options.getNumberRounds();
    }

    @Override
    public Collection<Round> getRounds() {
        return rounds;
    }

    @Override
    public List<ExpansionSet> getSets() {
        return sets;
    }

    @Override
    public void setBoosterInfo(String setsInfoShort) {
        this.setsInfoShort = setsInfoShort;
    }

    @Override
    public String getBoosterInfo() {
        return setsInfoShort;
    }

    @Override
    public void quit(UUID playerId) {
        timeline.wake();
    }

    // can only be used, if tournament did not start yet?
    @Override
    public void leave(UUID playerId) {
        players.remove(playerId);
    }

    @Override
    public void submitDeck(UUID playerId, Deck deck) {
        TournamentPlayer player = players.get(playerId);
        synchronized (timeline) { // a deck can come in too late
            if (player != null && isConstructing()) {
                player.submitDeck(deck);
                timeline.wake();
            }
        }
    }

    @Override
    public boolean isConstructing() {
        synchronized (timeline) {
            return constructingSince == timeline.getChanges();
        }
    }

    @Override
    public void updateDeck(UUID playerId, Deck deck, boolean ignoreMainBasicLands) {
        TournamentPlayer player = players.getOrDefault(playerId, null);
        if (player == null) {
            return;
        }

        player.updateDeck(deck, ignoreMainBasicLands);
    }

    protected Round createRoundRandom() {
        Round round = new Round(rounds.size() + 1, this);
        rounds.add(round);
        List<TournamentPlayer> roundPlayers = getActivePlayers();

        // search the player with a bye last round
        List<TournamentPlayer> playerWithByes = getTournamentPlayersWithBye(roundPlayers);

        while (roundPlayers.size() > 1) {
            TournamentPlayer player1 = getNextAvailablePlayer(roundPlayers, playerWithByes);
            TournamentPlayer player2 = getNextAvailablePlayer(roundPlayers, playerWithByes);
            round.addPairing(new TournamentPairing(player1, player2));
        }

        if (!roundPlayers.isEmpty()) {
            // player free round - add to bye players of this round
            TournamentPlayer player1 = roundPlayers.get(0);
            round.getPlayerByes().add(player1);
            player1.setState(TournamentPlayerState.WAITING);
            player1.setStateInfo("Round Bye");
            updateResults();
        }
        return round;
    }

    private TournamentPlayer getNextAvailablePlayer(List<TournamentPlayer> roundPlayers, List<TournamentPlayer> playerWithByes) {
        TournamentPlayer nextPlayer;
        if (playerWithByes.isEmpty()) {
            int i = RandomUtil.nextInt(roundPlayers.size());
            nextPlayer = roundPlayers.get(i);
            roundPlayers.remove(i);
        } else { // prefer players with byes to pair
            Iterator<TournamentPlayer> iterator = playerWithByes.iterator();
            nextPlayer = iterator.next();
            iterator.remove();
            roundPlayers.remove(nextPlayer);
        }
        return nextPlayer;
    }

    private List<TournamentPlayer> getTournamentPlayersWithBye(List<TournamentPlayer> roundPlayers) {
        List<TournamentPlayer> playersWithBye = new ArrayList<>();
        if (rounds.size() > 1) {
            for (int i = rounds.size() - 2; i >= 0; i--) {
                Round oldRound = rounds.get(i);
                if (oldRound != null && !oldRound.getPlayerByes().isEmpty()) {
                    TournamentPlayer tournamentPlayerWithBye = oldRound.getPlayerByes().iterator().next();
                    if (roundPlayers.contains(tournamentPlayerWithBye)) {
                        playersWithBye.add(tournamentPlayerWithBye);
                    }
                }
            }
        }
        return playersWithBye;
    }

    protected void playRound(Round round) {
        for (TournamentPairing pair : round.getPairs()) {
            playMatch(pair, "round " + round.getRoundNumber() + " game " + round.getPairs().indexOf(pair));
        }
        updateResults(); // show points from byes
        while (!round.isRoundOver()) {
            try {
                //TODO: improve this
                Thread.sleep(1000);
            } catch (InterruptedException ex) {
                Logger.getLogger(TournamentImpl.class).warn("TournamentImpl playRound error ", ex);
                break;
            }
        }
        updateResults();
    }

    protected List<TournamentPlayer> getActivePlayers() {
        List<TournamentPlayer> activePlayers = new ArrayList<>();
        for (TournamentPlayer player : players.values()) {
            if (!player.isEliminated()) {
                activePlayers.add(player);
            }
        }
        return activePlayers;
    }

    /**
     *
     */
    @Override
    public void updateResults() {
        for (TournamentPlayer player : players.values()) {
            player.setResults("");
            player.setPoints(0);
            player.setStateInfo("");
        }

        // multiple games tourney
        for (Round round : rounds) {
            for (TournamentPairing pair : round.getPairs()) {
                Match match = pair.getMatch();
                if (match != null && match.hasEnded()) {
                    TournamentPlayer tp1 = pair.getPlayer1();
                    TournamentPlayer tp2 = pair.getPlayer2();
                    MatchPlayer mp1 = match.getPlayer(pair.getPlayer1().getPlayer().getId());
                    MatchPlayer mp2 = match.getPlayer(pair.getPlayer2().getPlayer().getId());

                    // set player state if they finished the round
                    // for elimination getRoundNumber = 0 so never true here
                    if (round.getRoundNumber() == rounds.size()) {
                        match.setTournamentRound(round.getRoundNumber());
                        if (tp1.getState() == TournamentPlayerState.DUELING) {
                            if (round.getRoundNumber() == getNumberRounds()) {
                                tp1.setState(TournamentPlayerState.FINISHED);
                            } else {
                                tp1.setState(TournamentPlayerState.WAITING);
                            }
                        }
                        if (tp2.getState() == TournamentPlayerState.DUELING) {
                            if (round.getRoundNumber() == getNumberRounds()) {
                                tp2.setState(TournamentPlayerState.FINISHED);
                            } else {
                                tp2.setState(TournamentPlayerState.WAITING);
                            }
                        }
                    }

                    // Add round result
                    tp1.setResults(addRoundResult(round.getRoundNumber(), pair, tp1, tp2));
                    tp2.setResults(addRoundResult(round.getRoundNumber(), pair, tp2, tp1));

                    // Add points
                    if ((!mp1.hasQuit() && mp1.getWins() > mp2.getWins()) || mp2.hasQuit()) {
                        tp1.setPoints(tp1.getPoints() + 3);
                    } else if ((!mp2.hasQuit() && mp1.getWins() < mp2.getWins()) || mp1.hasQuit()) {
                        tp2.setPoints(tp2.getPoints() + 3);
                    } else {
                        tp1.setPoints(tp1.getPoints() + 1);
                        tp2.setPoints(tp2.getPoints() + 1);
                    }
                }
            }
            for (TournamentPlayer tp : round.getPlayerByes()) {
                tp.setResults(tp.getResults() + 'R' + round.getRoundNumber() + ' ' + "Bye ");
                tp.setPoints(tp.getPoints() + 3);
            }
        }
    }

    private static String addRoundResult(int round, TournamentPairing pair, TournamentPlayer tournamentPlayer, TournamentPlayer opponentPlayer) {
        String playerResult = tournamentPlayer.getResults() + 'R' + round + ' ' +
                getMatchResultString(tournamentPlayer, opponentPlayer, pair.getMatch());
        return playerResult;
    }

    private static String getMatchResultString(TournamentPlayer p1, TournamentPlayer p2, Match match) {
        MatchPlayer mp1 = match.getPlayer(p1.getPlayer().getId());
        MatchPlayer mp2 = match.getPlayer(p2.getPlayer().getId());
        StringBuilder matchResult = new StringBuilder();
        matchResult.append(p2.getPlayer().getName());
        matchResult.append(" [").append(mp1.getWins());
        if (mp1.hasQuit()) {
            matchResult.append(mp1.getPlayer().hasIdleTimeout() ? "I" : (mp1.getPlayer().hasTimerTimeout() ? "T" : "Q"));
        }
        matchResult.append('-').append(mp2.getWins());
        if (mp2.hasQuit()) {
            matchResult.append(mp2.getPlayer().hasIdleTimeout() ? "I" : (mp2.getPlayer().hasTimerTimeout() ? "T" : "Q"));
        }
        if (match.getDraws() > 0) {
            matchResult.append('-').append(match.getDraws());
        }
        matchResult.append("] ");
        return matchResult.toString();
    }

    @Override
    public boolean isDoneConstructing() {
        for (TournamentPlayer player : this.players.values()) {
            if (!player.isDoneConstructing()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean allJoined() {
        for (TournamentPlayer player : this.players.values()) {
            if (!player.isJoined()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void addTableEventListener(Listener<TableEvent> listener) {
        tableEventSource.addListener(listener);
    }

    @Override
    public void addPlayerQueryEventListener(Listener<PlayerQueryEvent> listener) {
        playerQueryEventSource.addListener(listener);
    }

    @Override
    public void fireConstructEvent(UUID playerId) {
        // no time runs while the tournament is held
        int time = timeline.getHeldBy() != null ? 0 : getOptions().getLimitedOptions().getConstructionTime();
        playerQueryEventSource.construct(playerId, "Construct", time);
    }

    // the tournament's steps

    @Override
    public void start() {
        openBoosters();
        boolean over = false;
        int seeks = -1; // when the players got what they have
        while (!over && !isAbort()) {
            int changes; // what changes from here on is noticed
            TournamentPoint.Kind step;
            TimelinePosition position;
            boolean wentThere;
            synchronized (timeline) { // all of it from the same moment
                changes = timeline.getChanges();
                step = timeline.getStep();
                position = timeline.getPosition();
                wentThere = seeks != timeline.getSeeks();
                if (wentThere) {
                    seeks = timeline.getSeeks();
                    dealCards(seeks > 0);
                }
            }
            timeline.tellAll(); // everybody knows why they get other cards now
            switch (step) {
                case PICK:
                    draft();
                    break;
                case DECKS:
                    construct(changes);
                    break;
                case GAME:
                    over = playGames(changes, wentThere ? savedGames.get(position) : null, position);
                    break;
            }
        }
        winners();
        end();
    }

    /**
     * The draft this kind of tournament starts with, null if there is none
     */
    protected Draft createDraft() {
        return null;
    }

    private Draft newDraft() {
        Draft newDraft = createDraft();
        if (newDraft != null) {
            newDraft.setTimeline(timeline);
            for (TournamentPlayer player : players.values()) {
                newDraft.addPlayer(player.getPlayer());
            }
        }
        return newDraft;
    }

    private void openBoosters() {
        if (saved != null) {
            takeSavedSeats();
            saved.load(timeline);
            savedGames.putAll(saved.games());
            return;
        }
        Draft newDraft = newDraft();
        if (newDraft != null) {
            newDraft.openBoosters();
        } else if (tournamentType.isLimited()) {
            timeline.open(Collections.singletonList(openPools()), 0, true);
        } else {
            timeline.open(Collections.emptyList(), 0, false);
        }
    }

    // the saved tournament's seats are its players', by name
    private void takeSavedSeats() {
        Map<UUID, TournamentPlayer> seats = new LinkedHashMap<>();
        for (String name : saved.seatNames()) {
            for (Map.Entry<UUID, TournamentPlayer> entry : players.entrySet()) {
                if (entry.getValue().getPlayer().getName().equals(name)) {
                    seats.put(entry.getKey(), entry.getValue());
                }
            }
        }
        if (seats.size() != players.size() || seats.size() != saved.seatNames().size()) {
            throw new IllegalStateException("The saved tournament needs these players: " + String.join(", ", saved.seatNames()));
        }
        players = seats;
    }

    @Override
    public String save(String xmageVersion, String runningGame) {
        SavedTournamentJson.Header header = new SavedTournamentJson.Header();
        header.xmageVersion = xmageVersion;
        header.tournamentType = options.getTournamentType();
        if (options.getLimitedOptions() != null) {
            header.sets = options.getLimitedOptions().getSetCodes();
            header.cube = options.getLimitedOptions().getDraftCubeName();
        }
        header.gameType = options.getMatchOptions().getGameType();
        header.deckType = options.getMatchOptions().getDeckType();
        List<String> names = new ArrayList<>();
        List<Boolean> humans = new ArrayList<>();
        for (TournamentPlayer player : players.values()) {
            names.add(player.getPlayer().getName());
            humans.add(player.getPlayer().isHuman());
        }
        synchronized (timeline) {
            Map<TimelinePosition, String> games = new LinkedHashMap<>(savedGames);
            if (runningGame != null && timeline.getStep() == TournamentPoint.Kind.GAME) {
                games.put(timeline.getPosition(), runningGame);
            }
            return SavedTournamentJson.write(timeline, header, names, humans, games);
        }
    }

    // the cards each player opens without a draft
    private List<List<Card>> openPools() {
        LimitedOptions limitedOptions = options.getLimitedOptions();
        List<List<Card>> pools = new ArrayList<>();
        try (ObjectIds.Scope ignored = timeline.use("boosters")) {
            for (int seat = 0; seat < players.size(); seat++) {
                List<Card> pool = new ArrayList<>();
                if (limitedOptions.getDraftCube() != null) {
                    for (int i = 0; i < limitedOptions.getNumberBoosters(); i++) {
                        pool.addAll(limitedOptions.getDraftCube().createBooster());
                    }
                } else if (limitedOptions.getIsJumpstart()) {
                    pool.addAll(limitedOptions.jumpstartPacks == null
                            ? JumpstartPoolGenerator.generatePool()
                            : JumpstartPoolGenerator.generatePool(limitedOptions.jumpstartPacks));
                } else {
                    for (ExpansionSet set : sets) {
                        pool.addAll(set.createBooster());
                    }
                }
                pools.add(pool);
            }
        }
        return pools;
    }

    // gives everybody the cards they have where the timeline is, before the draft, deck building or the game goes on
    private void dealCards(boolean wentBack) {
        List<DeckCardLists> decks = timeline.getDecks();
        int seat = 0;
        for (TournamentPlayer player : players.values()) {
            if (!player.hasQuit()) {
                if (wentBack) {
                    player.resume();
                }
                if (timeline.getStep() == TournamentPoint.Kind.DECKS) {
                    player.setDeck(createPoolDeck(timeline.getPool(seat)));
                } else if (!decks.isEmpty()) {
                    player.submitDeck(loadDeck(decks.get(seat)));
                }
            }
            seat++;
        }
    }

    private Deck createPoolDeck(List<Card> pool) {
        Deck deck = new Deck();
        // a jumpstart deck is ready to play
        (options.getLimitedOptions().getIsJumpstart() ? deck.getCards() : deck.getSideboard()).addAll(pool);
        return deck;
    }

    private static Deck loadDeck(DeckCardLists cards) {
        try {
            return Deck.load(cards, false, false);
        } catch (GameException e) {
            throw new IllegalStateException("A deck built in the tournament can't be loaded: " + e.getMessage(), e);
        }
    }

    private void draft() {
        draft = newDraft();
        for (TournamentPlayer player : players.values()) {
            player.setState(TournamentPlayerState.DRAFTING);
        }
        tableEventSource.fireTableEvent(EventType.START_DRAFT, null, draft);
        draft.waitForStart();
        draft.start();
        Iterator<DraftPlayer> seats = draft.getPlayers().iterator();
        for (TournamentPlayer player : players.values()) {
            DraftPlayer draftPlayer = seats.next();
            draftPlayer.prepareDeck();
            player.setDeck(draftPlayer.getDeck());
        }
        draft = null; // free its resources
    }

    // Everybody builds a deck. While the timeline is held they only see their cards
    private void construct(int changes) {
        boolean held = timeline.getHeldBy() != null;
        tableEventSource.fireTableEvent(EventType.CONSTRUCT);
        timeline.arrived(changes);
        for (TournamentPlayer player : players.values()) {
            if (!player.hasQuit()) {
                player.setConstructing();
            }
        }
        if (!held) {
            synchronized (timeline) {
                constructingSince = changes;
            }
        }
        List<Thread> builders = new ArrayList<>();
        int seat = 0;
        for (TournamentPlayer player : players.values()) {
            String purpose = "deck " + seat;
            seat++;
            if (player.hasQuit()) {
                continue;
            }
            if (!held || player.getPlayer().isHuman()) {
                Thread builder = new Thread(() -> {
                    try (ObjectIds.Scope ignored = timeline.use(purpose)) {
                        player.getPlayer().construct(this, player.getDeck());
                    }
                });
                builder.start();
                builders.add(builder);
            }
        }
        timeline.waitForChange(changes, () -> isAbort() || !held && isDoneConstructing());
        for (Thread builder : builders) {
            try {
                builder.join(); // a deck built late must not come in for another pool
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        synchronized (timeline) {
            constructingSince = -1;
        }
        if (!isAbort() && !held && isDoneConstructing()) {
            List<DeckCardLists> decks = new ArrayList<>();
            for (TournamentPlayer player : players.values()) {
                decks.add(player.getDeck() == null ? null : player.getDeck().prepareCardsOnlyDeck());
            }
            timeline.record(changes, TournamentPoint.decks(decks));
        }
    }

    // returns whether the games are over: otherwise the tournament went somewhere else
    private boolean playGames(int changes, String savedGame, TimelinePosition position) {
        for (TournamentPlayer player : players.values()) {
            if (player.getPlayer().autoLoseGame()) {
                player.setEliminated();
                player.setResults("Auto Eliminated");
            }
        }
        if (options.getMatchOptions().isSingleGameTourney()) {
            return playSingleGame(changes, savedGame, position);
        }
        playRounds();
        return true;
    }

    /**
     * Plays round after round of games with two players each
     */
    protected abstract void playRounds();

    // one game with all players, or a saved one from where it was left
    private boolean playSingleGame(int changes, String savedGame, TimelinePosition position) {
        if (savedGame == null && timeline.getHeldBy() != null) {
            // there is nothing to see of a game that didn't begin yet
            timeline.arrived(changes);
            timeline.waitForChange(changes, this::isAbort);
            return false;
        }
        MultiplayerRound round = new MultiplayerRound(0, this);
        MatchOptions matchOptions = createMatchOptions("game");
        matchOptions.setAttackOption(MultiplayerAttackOption.MULTIPLE);
        for (TournamentPlayer player : getActivePlayers()) {
            round.addPlayer(player);
            matchOptions.getPlayerTypes().add(player.getPlayerType());
        }
        if (savedGame != null) {
            SavedGameJson game = SavedGameJson.read(savedGame);
            if (game.seatNames().size() == round.getAllPlayers().size()) { // nobody left since
                matchOptions.setSavedGame(game.timeline(), game.seatNames());
            }
        }
        updateResults();
        tableEventSource.fireTableEvent(EventType.START_MULTIPLAYER_MATCH, round, matchOptions);
        if (!options.isTimelineEnabled()) {
            // the tourney ends immediately and keeps one game active for better performance
            // and less max tourney restrictions on the server
            return true;
        }

        timeline.arrived(changes);
        // holding the tournament doesn't matter here: the game is held then
        for (int seen = changes; timeline.getPosition().equals(position); seen = timeline.getChanges()) {
            timeline.waitForChange(seen, () -> isAbort() || round.isRoundOver());
            if (isAbort() || round.isRoundOver()) {
                return true;
            }
        }
        tableEventSource.fireTableEvent(EventType.SUSPEND_MULTIPLAYER_MATCH, round, matchOptions);
        if (round.getSavedGame() != null) {
            savedGames.put(position, round.getSavedGame());
        }
        return false;
    }

    // each match has options of its own
    private MatchOptions createMatchOptions(String purpose) {
        MatchOptions matchOptions = options.getMatchOptions().copy();
        matchOptions.getPlayerTypes().clear();
        matchOptions.setGameSeed(timeline.getSeed(purpose));
        return matchOptions;
    }

    private void playMatch(TournamentPairing pair, String purpose) {
        MatchOptions matchOptions = createMatchOptions(purpose);
        matchOptions.getPlayerTypes().add(pair.getPlayer1().getPlayerType());
        matchOptions.getPlayerTypes().add(pair.getPlayer2().getPlayerType());
        tableEventSource.fireTableEvent(EventType.START_MATCH, pair, matchOptions);
    }

    public void end() {
        endTime = new Date();
        tableEventSource.fireTableEvent(EventType.END);
    }

    @Override
    public Date getStartTime() {
        return new Date(startTime.getTime());
    }

    @Override
    public Date getEndTime() {
        if (endTime == null) {
            return null;
        }
        return new Date(endTime.getTime());
    }

    @Override
    public TournamentType getTournamentType() {
        return tournamentType;
    }

    @Override
    public void setTournamentType(TournamentType tournamentType) {
        this.tournamentType = tournamentType;
    }

    protected void winners() {
        List<TournamentPlayer> winners = new ArrayList<>();
        int pointsWinner = 1; // with less than 1 point you can't win
        for (TournamentPlayer tournamentPlayer : this.getPlayers()) {
            if (pointsWinner < tournamentPlayer.getPoints()) {
                winners.clear();
                winners.add(tournamentPlayer);
                pointsWinner = tournamentPlayer.getPoints();
            } else if (pointsWinner == tournamentPlayer.getPoints()) {
                winners.add(tournamentPlayer);
            }
        }
        // set winner state for the players with the most points > 0
        for (TournamentPlayer tournamentPlayer : winners) {
            tournamentPlayer.setStateInfo("Winner");
        }
    }

    @Override
    public void cleanUpOnTournamentEnd() {
        for (TournamentPlayer tournamentPlayer : players.values()) {
            tournamentPlayer.cleanUpOnTournamentEnd();
        }
    }

    @Override
    public boolean isAbort() {
        return abort;
    }

    @Override
    public void setAbort(boolean abort) {
        this.abort = abort;
        timeline.wake();
    }

    @Override
    public String getTournamentState() {
        return tournamentState;
    }

    @Override
    public TournamentTimeline getTimeline() {
        return timeline;
    }

    @Override
    public void setTournamentState(String tournamentState) {
        this.tournamentState = tournamentState;
    }

    @Override
    public Date getStepStartTime() {
        if (stepStartTime != null) {
            return new Date(stepStartTime.getTime());
        }
        return null;
    }

    @Override
    public void setStartTime() {
        this.startTime = new Date();
    }

    @Override
    public void setStepStartTime(Date stepStartTime) {
        this.stepStartTime = stepStartTime;
    }

    @Override
    public Draft getDraft() {
        return draft;
    }

    @Override
    public TourneyProto toProto() {
        TourneyProto.Builder tourneyBuilder = TourneyProto.newBuilder()
                .setBoosterInfo(this.getBoosterInfo());
        for (TournamentPlayer player : players.values()) {
            TournamentPlayer replacedPlayer = player.getReplacedTournamentPlayer();
            if (replacedPlayer != null) {
                player = replacedPlayer;
            }
            tourneyBuilder.addPlayersBuilder().mergeFrom(player.toProto());
        }
        for (Round round : rounds) {
            TourneyRoundProto.Builder roundBuilder = tourneyBuilder.addRoundsBuilder()
                    .setRound(round.getRoundNumber());
            for (TournamentPairing pair : round.getPairs()) {
                Match match = pair.getMatch();
                if (match != null && match.hasEnded()) {
                    MatchProto.Builder matchBuilder = roundBuilder.addMatchesBuilder()
                            .setName(match.getName())
                            .setGameType(match.getOptions().getGameType())
                            .setDeckType(match.getOptions().getDeckType())
                            .setGames(match.getNumGames())
                            .setDraws(match.getDraws())
                            .addPlayers(matchToProto(match, pair.getPlayer1()))
                            .addPlayers(matchToProto(match, pair.getPlayer2()))
                            .setMatchOptions(match.getOptions().toProto())
                            .setEndTimeMs((match.getEndTime() != null ? match.getEndTime() : new Date()).getTime());
                }
            }
            for (TournamentPlayer tp : round.getPlayerByes()) {
                roundBuilder.addByes(tp.getPlayer().getName());
            }
        }
        return tourneyBuilder.build();
    }

    private MatchPlayerProto matchToProto(Match match, TournamentPlayer player) {
        MatchPlayer matchPlayer = match.getPlayer(player.getPlayer().getId());
        MatchQuitStatus quit = !matchPlayer.hasQuit() ? MatchQuitStatus.NO_MATCH_QUIT
                : matchPlayer.getPlayer().hasIdleTimeout() ? MatchQuitStatus.IDLE_TIMEOUT
                : matchPlayer.getPlayer().hasTimerTimeout() ? MatchQuitStatus.TIMER_TIMEOUT
                : MatchQuitStatus.QUIT;
        return MatchPlayerProto.newBuilder()
                .setName(player.getPlayer().getName())
                .setHuman(player.getPlayer().isHuman())
                .setWins(matchPlayer.getWins())
                .setQuit(quit)
                .build();
    }

}
