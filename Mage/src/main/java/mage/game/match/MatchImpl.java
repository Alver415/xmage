package mage.game.match;

import mage.cards.decks.Deck;
import mage.game.Game;
import mage.game.GameException;
import mage.game.GameInfo;
import mage.game.events.Listener;
import mage.game.events.TableEvent;
import mage.game.events.TableEvent.EventType;
import mage.game.events.TableEventSource;
import mage.game.result.ResultProtos.MatchProto;
import mage.game.result.ResultProtos.MatchQuitStatus;
import mage.game.timeline.TimelineRecord;
import mage.game.timeline.TimelineRecordJson;
import mage.players.Player;
import mage.util.CardUtil;
import mage.util.DateFormat;
import mage.util.ObjectIds;
import mage.util.RandomUtil;
import mage.util.ThreadUtils;
import org.apache.log4j.Logger;

import java.util.*;

/**
 * @author BetaSteward_at_googlemail.com
 */
public abstract class MatchImpl implements Match {

    private static final Logger logger = Logger.getLogger(MatchImpl.class);

    protected UUID id = UUID.randomUUID();
    protected List<MatchPlayer> players = new ArrayList<>();
    protected List<Game> games = new ArrayList<>();
    protected List<GameInfo> gamesInfo = new ArrayList<>();
    protected UUID tableId;

    protected MatchOptions options;

    protected TableEventSource tableEventSource = new TableEventSource();

    protected Date startTime;
    protected Date endTime;

    protected int draws;

    private volatile boolean gameOpen; // see setGameOpen
    private Game recordedGame; // the last result recorded, see endGame
    private final List<MatchPlayer> recordedWinners = new ArrayList<>();
    private boolean recordedDraw;
    protected int startedGames;

    protected boolean replayAvailable;

    public MatchImpl(MatchOptions options) {
        this.options = options;
        this.startTime = new Date(); // to avaoid null pointer exceptions
        replayAvailable = false;
        draws = 0;
    }

    @Override
    public List<MatchPlayer> getPlayers() {
        return players;
    }

    @Override
    public MatchPlayer getPlayer(UUID playerId) {
        for (MatchPlayer player : players) {
            if (player.getPlayer().getId().equals(playerId)) {
                return player;
            }
        }
        return null;
    }

    @Override
    public void addPlayer(Player player, Deck deck) {
        MatchPlayer matchPlayer = new MatchPlayer(player, deck, this);
        player.setMatchPlayer(matchPlayer);
        players.add(matchPlayer);
    }

    @Override
    public boolean quitMatch(UUID playerId) {
        MatchPlayer mPlayer = getPlayer(playerId);
        if (mPlayer != null) {
            if (!hasStarted()) {
                return players.remove(mPlayer);
            }
            mPlayer.setQuit(true);
            synchronized (this) {
                this.notifyAll();
            }
            checkIfMatchEnds();
            return true;
        }
        return false;
    }

    @Override
    public void startMatch() {
        this.startTime = new Date();
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public String getName() {
        return options.getName();
    }

    @Override
    public MatchOptions getOptions() {
        return options;
    }

    @Override
    public boolean hasEnded() {
        if (gameOpen) {
            return false;
        }
        // Some workarounds to end match if for unknown reason the match was not ended regularly
        if (getGame() == null && isDoneSideboarding()) {
            checkIfMatchEnds();
        }
        if (getGame() != null && getGame().hasEnded()) {
            for (MatchPlayer matchPlayer : players) {
                if (matchPlayer.getPlayer().hasQuit() && !matchPlayer.hasQuit()) {
                    logger.warn("MatchPlayer was not set to quit matchId " + this.getId() + " - " + matchPlayer.getName());
                    matchPlayer.setQuit(true);
                }
            }
            checkIfMatchEnds();
        }
        return endTime != null;
    }

    @Override
    public boolean hasStarted() {
        return startedGames > 0;
    }

    @Override
    public boolean checkIfMatchEnds() {
        int activePlayers = 0;
        MatchPlayer matchWinner = null;
        for (MatchPlayer matchPlayer : players) {
            if (!matchPlayer.hasQuit()) {
                activePlayers++;
                matchWinner = matchPlayer;
            }
            if (matchPlayer.getWins() >= options.getWinsNeeded()) {
                matchPlayer.setMatchWinner(true);
                endTime = new Date();
                return true;
            }
        }
        if (activePlayers < 2) {
            if (matchWinner != null) {
                matchWinner.setMatchWinner(true);
            }
            endTime = new Date();
            return true;
        }
        return false;
    }

    @Override
    public Game getGame() {
        if (games.isEmpty()) {
            return null;
        }
        return games.get(games.size() - 1);
    }

    @Override
    public List<Game> getGames() {
        return games;
    }

    @Override
    public void addGame() {
        startedGames++;
    }

    @Override
    public int getNumGames() {
        return startedGames;
    }

    @Override
    public int getWinsNeeded() {
        return options.getWinsNeeded();
    }

    @Override
    public int getFreeMulligans() {
        return options.getFreeMulligans();
    }

    protected void initGame(Game game) throws GameException {
        game.setTableId(this.tableId);
        // the first game loads a saved one: it starts the way the saved game did (see MatchOptions.setSavedGame)
        TimelineRecord saved = games.isEmpty() ? savedGame() : null;
        addGame(); // raises only the number
        if (saved != null) {
            game.setRandomSeed(saved.getRandomSeed());
            game.getState().initIdGenerator(saved.getIdSeed());
            seatAsSaved();
        } else if (options.getGameSeed() != null) {
            // a fixed seed: the seating and the game's seeds follow from it, see MatchOptions.setGameSeed
            Random seeded = new Random(options.getGameSeed() + getNumGames() - 1);
            if (options.getSeatOrder().isEmpty()) {
                Collections.shuffle(this.players, seeded);
            } else {
                seatInOrder();
            }
            game.setRandomSeed(seeded.nextLong());
            game.getState().initIdGenerator(seeded.nextLong());
        } else if (options.getSeatOrder().isEmpty()) {
            shufflePlayers();
        } else {
            seatInOrder();
        }
        // a timeline game can be saved and loaded again (see TimelineRecord): its starting state must follow from its
        // seeds, so players and cards are set up with the game's own ids, the cards made again from the decklists
        boolean rebuildable = saved != null || options.isTimelineEnabled();
        try (ObjectIds.Scope ignored = rebuildable ? ObjectIds.use(game.getState().getIdGenerator()) : null) {
            initPlayers(game, rebuildable);
        }
        if (saved != null) {
            List<UUID> seats = new ArrayList<>(game.getState().getPlayers().keySet());
            game.loadTimeline(saved.withPlayers(seats));
        }
        game.setPriorityTime(options.getMatchTimeLimit().getPrioritySecs());
        game.setBufferTime(options.getMatchBufferTime().getBufferSecs());
    }

    private TimelineRecord savedGame() throws GameException {
        if (options.getSavedGame() == null || options.getSavedGame().isEmpty()) {
            return null;
        }
        try {
            return TimelineRecordJson.read(options.getSavedGame());
        } catch (IllegalArgumentException e) {
            throw new GameException("The saved game can't be read: " + e.getMessage());
        }
    }

    // the players in the match's seat order, by name (MatchOptions.getSeatOrder); the unnamed fill the places left.
    // The game's turn order runs against the order its players are added in (PlayerList.add puts each before the last)
    private void seatInOrder() {
        List<MatchPlayer> unnamed = new ArrayList<>(players);
        List<MatchPlayer> places = new ArrayList<>();
        for (String name : options.getSeatOrder()) {
            MatchPlayer named = null;
            for (MatchPlayer player : unnamed) {
                if (player.getName().equals(name)) {
                    named = player;
                    break;
                }
            }
            unnamed.remove(named);
            places.add(named); // null: a place for someone unnamed
        }
        List<MatchPlayer> ordered = new ArrayList<>();
        for (MatchPlayer named : places) {
            if (named != null) {
                ordered.add(named);
            } else if (!unnamed.isEmpty()) {
                ordered.add(unnamed.remove(0));
            }
        }
        ordered.addAll(unnamed);
        Collections.reverse(ordered);
        players.clear();
        players.addAll(ordered);
    }

    // the players in the saved game's order, by name (MatchOptions.getSavedGameSeats)
    private void seatAsSaved() throws GameException {
        List<String> seats = options.getSavedGameSeats();
        if (seats.size() != players.size()) {
            throw new GameException("The saved game has " + seats.size() + " players, the match " + players.size() + ".");
        }
        List<MatchPlayer> ordered = new ArrayList<>();
        for (String name : seats) {
            MatchPlayer found = null;
            for (MatchPlayer player : players) {
                if (player.getName().equals(name) && !ordered.contains(player)) {
                    found = player;
                    break;
                }
            }
            if (found == null || found.hasQuit() || found.getDeck() == null) {
                throw new GameException("The saved game's seat " + name + " has no player with a deck.");
            }
            ordered.add(found);
        }
        players.clear();
        players.addAll(ordered);
    }

    private void initPlayers(Game game, boolean rebuildDecks) throws GameException {
        for (MatchPlayer matchPlayer : this.players) {
            if (!matchPlayer.hasQuit() && matchPlayer.getDeck() != null) {
                matchPlayer.getPlayer().init(game);
                // the deck's cards were made when the player joined, with random ids: the game gets its own
                Deck deck = rebuildDecks ? Deck.load(matchPlayer.getDeck().prepareCardsOnlyDeck(), false, false) : matchPlayer.getDeck();
                game.loadCards(deck.getCards(), matchPlayer.getPlayer().getId());
                game.loadCards(deck.getSideboard(), matchPlayer.getPlayer().getId());
                game.addPlayer(matchPlayer.getPlayer(), deck); // TODO: keeps old player?!
                // time limits
                matchPlayer.getPlayer().setBufferTimeLeft(options.getMatchBufferTime().getBufferSecs());
                if (games.isEmpty()) {
                    // first game
                    matchPlayer.getPlayer().setPriorityTimeLeft(options.getMatchTimeLimit().getPrioritySecs());
                } else {
                    // 2+ games must keep times
                    if (matchPlayer.getPriorityTimeLeft() > 0) {
                        matchPlayer.getPlayer().setPriorityTimeLeft(matchPlayer.getPriorityTimeLeft());
                    }
                }
            } else {
                if (matchPlayer.getDeck() == null) {
                    logger.error("Match: " + this.getId() + " " + matchPlayer.getName() + " has no deck.");
                }
            }
        }
    }

    protected void shufflePlayers() {
        Collections.shuffle(this.players, RandomUtil.getRandom());
    }

    @Override
    public void setGameOpen(boolean gameOpen) {
        this.gameOpen = gameOpen;
    }

    @Override
    public void endGame() {
        Game game = getGame();
        if (game == recordedGame) {
            forgetResult();
        }
        recordedGame = game;
        recordedWinners.clear();
        recordedDraw = game.isADraw();
        for (MatchPlayer matchPlayer : this.players) {
            Player player = game.getPlayer(matchPlayer.getPlayer().getId());
            if (player != null) {
                // get the left time from player priority timer
                if (game.getPriorityTime() > 0) {
                    matchPlayer.setPriorityTimeLeft(player.getPriorityTimeLeft());
                }
                if (player.hasQuit()) {
                    matchPlayer.setQuit(true);
                }
                if (player.hasWon()) {
                    matchPlayer.addWin();
                    recordedWinners.add(matchPlayer);
                }
            }
        }
        if (recordedDraw) {
            addDraw();
        }
        checkIfMatchEnds();
        game.fireGameEndInfo();
        gamesInfo.add(createGameInfo(game));
    }

    // the last game was played on to another end: its result counts instead
    private void forgetResult() {
        recordedWinners.forEach(MatchPlayer::removeWin);
        if (recordedDraw) {
            draws--;
        }
        gamesInfo.remove(gamesInfo.size() - 1);
        players.forEach(player -> player.setMatchWinner(false));
        endTime = null;
    }

    @Override
    public GameInfo createGameInfo(Game game) {
        StringBuilder playersInfo = new StringBuilder();
        int counter = 0;

        for (MatchPlayer matchPlayer : getPlayers()) {
            if (counter > 0) {
                playersInfo.append(" - ");
            }
            playersInfo.append(matchPlayer.getName());
            counter++;
        }

        String state;
        String result;
        String duelingTime = "";
        if (game.hasEnded()) {
            if (game.getEndTime() != null) {
                duelingTime = " (" + DateFormat.getDuration((game.getEndTime().getTime() - game.getStartTime().getTime()) / 1000) + ')';
            }
            state = "Finished" + duelingTime;
            result = game.getWinner();
        } else {
            if (game.getStartTime() != null) {
                duelingTime = " (" + DateFormat.getDuration((new Date().getTime() - game.getStartTime().getTime()) / 1000) + ')';
            }
            state = "Dueling" + duelingTime;
            result = "";
        }
        return new GameInfo(0, this.getId(), game.getId(), state, result, playersInfo.toString(), tableId);
    }

    @Override
    public List<GameInfo> getGamesInfo() {
        return gamesInfo;
    }

    @Override
    public void setTableId(UUID tableId) {
        this.tableId = tableId;

        // sync tableId with all games (needs for data collectors)
        this.games.forEach(game -> game.setTableId(tableId));
    }

    @Override
    public void setTournamentRound(int round) {
        for (GameInfo gameInfo : gamesInfo) {
            gameInfo.setRoundNum(round);
        }
    }

    @Override
    public UUID getChooser() {
        UUID loserId = null;
        Game game = getGame();
        for (MatchPlayer player : this.players) {
            Player p = game.getPlayer(player.getPlayer().getId());
            if (p != null && p.hasLost() && !p.hasQuit()) {
                loserId = p.getId();
            }
        }
        return loserId;
    }

    @Override
    public void addTableEventListener(Listener<TableEvent> listener) {
        tableEventSource.addListener(listener);
    }

    @Override
    public void sideboard() {
        ThreadUtils.ensureRunInGameThread();

        for (MatchPlayer player : this.players) {
            if (!player.hasQuit()) {
                if (player.getDeck() != null) {
                    player.setSideboarding();
                    player.getPlayer().sideboard(this, player.getDeck());
                } else {
                    logger.error("Player " + player.getName() + " has no deck: " + player.getPlayer().getId());
                }
            }
        }
        synchronized (this) {
            while (!isDoneSideboarding()) {
                try {
                    this.wait();
                } catch (InterruptedException ignore) {
                }
            }
        }
    }

    @Override
    public boolean isDoneSideboarding() {
        for (MatchPlayer player : this.players) {
            if (!player.hasQuit() && !player.isDoneSideboarding()) {
                return false;
            }
        }
        return true;

    }

    //@Override
    public boolean areAllDoneSideboarding() {
        int count = 0;
        for (MatchPlayer player : this.players) {
            if (!player.hasQuit() && player.isDoneSideboarding()) {
                return true;
            }
            if (player.hasQuit()) {
                count++;
            }
        }
        return count < this.players.size();
    }

    @Override
    public void fireSideboardEvent(UUID playerId, Deck deck) {
        MatchPlayer player = getPlayer(playerId);
        if (player != null) {
            tableEventSource.fireTableEvent(EventType.SIDEBOARD, playerId, deck, SIDEBOARD_TIME);
        }
    }

    @Override
    public void submitDeck(UUID playerId, Deck deck) {
        MatchPlayer player = getPlayer(playerId);
        if (player != null) {
            // workaround to keep deck name for Tiny Leaders because it must be hidden for players
            deck.setName(player.getDeck().getName());
            player.submitDeck(deck);
        }
        synchronized (this) {
            this.notifyAll();
        }
    }

    @Override
    public void updateDeck(UUID playerId, Deck deck, boolean ignoreMainBasicLands) {
        // used for auto-save deck
        MatchPlayer player = getPlayer(playerId);
        if (player == null) {
            return;
        }

        player.updateDeck(deck, ignoreMainBasicLands);
    }

    protected String createGameStartMessage() {
        StringBuilder sb = new StringBuilder();
        sb.append("<br/><b>Match score:</b><br/>");
        for (MatchPlayer mp : this.getPlayers()) {
            sb.append("   ").append(mp.getPlayer().getLogName());
            sb.append(" - ").append(mp.getWins()).append(mp.getWins() == 1 ? " win" : " wins");
            if (mp.hasQuit()) {
                sb.append(" QUITTED");
            }
            sb.append("<br/>");
        }
        if (getDraws() > 0) {
            sb.append("   Draws: ").append(getDraws()).append("<br/>");
        }
        if (options.getRange() != null) {
            sb.append("   Range: ").append(options.getRange().toString()).append("<br/>");
        }
        sb.append("   Mulligan type: ").append(options.getMulliganType().toString()).append("<br/>");
        sb.append("   Free mulligans: ").append(options.getFreeMulligans()).append("<br/>");
        if (options.isPlaneChase()) {
            sb.append("   Planechase mode activated").append("<br/>");
        }
        sb.append("<br/>");
        sb.append("Match is ").append(this.getOptions().isRated() ? "" : "not ").append("rated<br/>");
        sb.append("You have to win ").append(this.getWinsNeeded()).append(this.getWinsNeeded() == 1 ? " game" : " games").append(" to win the complete match<br/>");
        sb.append("<br/>Game has started<br/><br/>");
        return sb.toString();
    }

    @Override
    public Date getStartTime() {
        if (startTime != null) {
            return new Date(startTime.getTime());
        }
        return null;
    }

    @Override
    public Date getEndTime() {
        if (endTime != null) {
            return new Date(endTime.getTime());
        }
        return null;
    }

    @Override
    public boolean isReplayAvailable() {
        return replayAvailable;
    }

    @Override
    public void setReplayAvailable(boolean replayAvailable) {
        this.replayAvailable = replayAvailable;
    }

    @Override
    public void cleanUpOnMatchEnd(boolean isSaveGameActivated, boolean isTournament) {
        for (MatchPlayer matchPlayer : players) {
            matchPlayer.cleanUpOnMatchEnd();
        }
        if ((!isSaveGameActivated && !isTournament) || this.getGame().isSimulation()) {
            this.getGames().clear();
        }
    }

    @Override
    public void addDraw() {
        ++draws;
    }

    @Override
    public int getDraws() {
        return draws;
    }

    @Override
    public void cleanUp() {
        for (MatchPlayer matchPlayer : players) {
            matchPlayer.cleanUpOnMatchEnd();
        }
        this.getGames().clear();
    }

    @Override
    public MatchProto toProto() {
        MatchProto.Builder builder = MatchProto.newBuilder()
                .setName(this.getName())
                .setGameType(this.getOptions().getGameType())
                .setDeckType(this.getOptions().getDeckType())
                .setGames(this.getNumGames())
                .setDraws(this.getDraws())
                .setMatchOptions(this.getOptions().toProto())
                .setEndTimeMs((this.getEndTime() != null ? this.getEndTime() : new Date()).getTime());
        for (MatchPlayer matchPlayer : this.getPlayers()) {
            MatchQuitStatus status = !matchPlayer.hasQuit() ? MatchQuitStatus.NO_MATCH_QUIT
                    : matchPlayer.getPlayer().hasTimerTimeout() ? MatchQuitStatus.TIMER_TIMEOUT
                    : matchPlayer.getPlayer().hasIdleTimeout() ? MatchQuitStatus.IDLE_TIMEOUT
                    : MatchQuitStatus.QUIT;
            builder.addPlayersBuilder()
                    .setName(matchPlayer.getName())
                    .setHuman(matchPlayer.getPlayer().isHuman())
                    .setQuit(status)
                    .setWins(matchPlayer.getWins());
        }
        return builder.build();
    }

}
