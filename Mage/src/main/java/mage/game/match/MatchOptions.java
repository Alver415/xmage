package mage.game.match;

import mage.cards.decks.DeckCardInfo;
import mage.constants.MatchBufferTime;
import mage.constants.MatchTimeLimit;
import mage.constants.MultiplayerAttackOption;
import mage.constants.RangeOfInfluence;
import mage.constants.SkillLevel;
import mage.game.mulligan.MulliganType;
import mage.game.result.ResultProtos;
import mage.players.PlayerType;
import mage.util.Copyable;

import java.io.Serializable;
import java.util.*;

/**
 * @author BetaSteward_at_googlemail.com
 */
public class MatchOptions implements Serializable, Copyable<MatchOptions> {

    protected String name;
    protected MultiplayerAttackOption attackOption = MultiplayerAttackOption.LEFT;
    protected RangeOfInfluence range = RangeOfInfluence.ALL;
    protected int winsNeeded;
    protected int freeMulligans;
    protected boolean customStartLifeEnabled;
    protected int customStartLife; // Only use if customStartLifeEnabled is True
    protected boolean customStartHandSizeEnabled;
    protected int customStartHandSize; // Only use if customStartHandSizeEnabled is True
    protected String gameType;
    protected String deckType;
    protected boolean limited;
    protected List<PlayerType> playerTypes = new ArrayList<>();
    protected boolean multiPlayer; // allow to play single game with all tourney's players
    protected String password;
    protected SkillLevel skillLevel = SkillLevel.CASUAL;
    protected boolean rollbackTurnsAllowed;
    protected boolean timelineEnabled; // whole game history: go back to any decision and forward again, see GameOptions
    protected String savedGame; // the first game loads this saved timeline (TimelineRecordJson), see setSavedGame
    protected List<String> savedGameSeats = new ArrayList<>();
    protected List<String> seatOrder = new ArrayList<>(); // fixed turn order instead of a shuffled one, see setSeatOrder
    protected Long gameSeed; // fixed start for the games' randomness and ids instead of a random one, see setGameSeed
    protected boolean spectatorsAllowed;
    protected boolean planeChase;
    protected int quitRatio;
    protected int minimumRating;
    protected int edhPowerLevel;
    protected boolean rated;
    protected Set<String> bannedUsers = new HashSet<>();

    protected MatchTimeLimit matchTimeLimit = MatchTimeLimit.NONE; // total time limit for priority
    protected MatchBufferTime matchBufferTime = MatchBufferTime.NONE; // additional/buffer time limit for each priority before real time ticking starts
    protected MulliganType mulliganType = MulliganType.GAME_DEFAULT;

    protected Collection<DeckCardInfo> perPlayerEmblemCards = Collections.emptySet();
    protected Collection<DeckCardInfo> globalEmblemCards = Collections.emptySet();

    public MatchOptions(String name, String gameType, boolean multiPlayer) {
        this.name = name;
        this.gameType = gameType;
        this.password = "";
        this.multiPlayer = multiPlayer;
    }

    protected MatchOptions(final MatchOptions options) {
        this.name = options.name;
        this.attackOption = options.attackOption;
        this.range = options.range;
        this.winsNeeded = options.winsNeeded;
        this.freeMulligans = options.freeMulligans;
        this.customStartLifeEnabled = options.customStartLifeEnabled;
        this.customStartLife = options.customStartLife;
        this.customStartHandSizeEnabled = options.customStartHandSizeEnabled;
        this.customStartHandSize = options.customStartHandSize;
        this.gameType = options.gameType;
        this.deckType = options.deckType;
        this.limited = options.limited;
        this.playerTypes = new ArrayList<>(options.playerTypes);
        this.multiPlayer = options.multiPlayer;
        this.password = options.password;
        this.skillLevel = options.skillLevel;
        this.rollbackTurnsAllowed = options.rollbackTurnsAllowed;
        this.timelineEnabled = options.timelineEnabled;
        this.savedGame = options.savedGame;
        this.savedGameSeats = new ArrayList<>(options.getSavedGameSeats());
        this.seatOrder = new ArrayList<>(options.getSeatOrder());
        this.gameSeed = options.gameSeed;
        this.spectatorsAllowed = options.spectatorsAllowed;
        this.planeChase = options.planeChase;
        this.quitRatio = options.quitRatio;
        this.minimumRating = options.minimumRating;
        this.edhPowerLevel = options.edhPowerLevel;
        this.rated = options.rated;
        this.bannedUsers = new HashSet<>(options.bannedUsers);
        this.matchTimeLimit = options.matchTimeLimit;
        this.matchBufferTime = options.matchBufferTime;
        this.mulliganType = options.mulliganType;
        this.perPlayerEmblemCards = options.perPlayerEmblemCards;
        this.globalEmblemCards = options.globalEmblemCards;
    }

    @Override
    public MatchOptions copy() {
        return new MatchOptions(this);
    }

    public boolean isSingleGameTourney() {
        return multiPlayer;
    }

    public String getName() {
        return name;
    }

    public MultiplayerAttackOption getAttackOption() {
        return attackOption;
    }

    public void setAttackOption(MultiplayerAttackOption attackOption) {
        this.attackOption = attackOption;
    }

    public RangeOfInfluence getRange() {
        return range;
    }

    public void setRange(RangeOfInfluence range) {
        this.range = range;
    }

    public int getWinsNeeded() {
        return winsNeeded;
    }

    public void setWinsNeeded(int winsNeeded) {
        this.winsNeeded = winsNeeded;
    }

    public int getFreeMulligans() {
        return freeMulligans;
    }

    public void setFreeMulligans(int freeMulligans) {
        this.freeMulligans = freeMulligans;
    }

    public boolean isCustomStartLifeEnabled() {
        return customStartLifeEnabled;
    }

    public void setCustomStartLifeEnabled(boolean value) {
        this.customStartLifeEnabled = value;
    }

    public int getCustomStartLife() {
        return customStartLife;
    }

    public void setCustomStartLife(int startLife) {
        this.customStartLife = startLife;
    }

    public boolean isCustomStartHandSizeEnabled() {
        return customStartHandSizeEnabled;
    }

    public void setCustomStartHandSizeEnabled(boolean value) {
        this.customStartHandSizeEnabled = value;
    }

    public int getCustomStartHandSize() {
        return customStartHandSize;
    }

    public void setCustomStartHandSize(int startHandSize) {
        this.customStartHandSize = startHandSize;
    }

    public String getGameType() {
        return gameType;
    }

    public void setGameType(String gameType) {
        this.gameType = gameType;
    }

    public String getDeckType() {
        return deckType;
    }

    public void setDeckType(String deckType) {
        this.deckType = deckType;
    }

    public List<PlayerType> getPlayerTypes() {
        return playerTypes;
    }

    public boolean isLimited() {
        return limited;
    }

    public void setLimited(boolean limited) {
        this.limited = limited;
    }

    public MatchTimeLimit getMatchTimeLimit() {
        return this.matchTimeLimit;
    }

    public void setMatchTimeLimit(MatchTimeLimit matchTimeLimit) {
        this.matchTimeLimit = Optional.ofNullable(matchTimeLimit).orElse(MatchTimeLimit.NONE);
    }

    public MatchBufferTime getMatchBufferTime() {
        return this.matchBufferTime;
    }

    public void setMatchBufferTime(MatchBufferTime matchBufferTime) {
        this.matchBufferTime = Optional.ofNullable(matchBufferTime).orElse(MatchBufferTime.NONE);
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public SkillLevel getSkillLevel() {
        return skillLevel;
    }

    public void setSkillLevel(SkillLevel skillLevel) {
        this.skillLevel = skillLevel;
    }

    public boolean isRollbackTurnsAllowed() {
        return rollbackTurnsAllowed;
    }

    public void setRollbackTurnsAllowed(boolean rollbackTurnsAllowed) {
        this.rollbackTurnsAllowed = rollbackTurnsAllowed;
    }

    /**
     * Games keep their whole history (timeline): players can go back to any decision and forward again, if all
     * players agree. See mage.view.TimelineView.
     */
    public boolean isTimelineEnabled() {
        return timelineEnabled;
    }

    public void setTimelineEnabled(boolean timelineEnabled) {
        this.timelineEnabled = timelineEnabled;
    }

    /**
     * A saved game (mage.game.timeline.TimelineRecordJson) for the match's first game to load: it starts as the saved
     * one did and replays it to the saved point. The players must have the saved game's decks. seats: the players'
     * names, the n-th taking the place of the saved game's n-th player (the game's turn order).
     */
    public void setSavedGame(String savedGame, List<String> seats) {
        this.savedGame = savedGame;
        this.savedGameSeats = seats == null ? new ArrayList<>() : new ArrayList<>(seats);
    }

    public String getSavedGame() {
        return savedGame;
    }

    public List<String> getSavedGameSeats() {
        return savedGameSeats == null ? Collections.emptyList() : Collections.unmodifiableList(savedGameSeats);
    }

    /**
     * Seats the players in this order, by name, instead of a shuffled one: the turn passes from each to the next (the
     * player to their left). It holds for every game of the match; who starts is still random. A player not named here
     * takes a place whose name nobody has, in the order they joined. Empty (the default): shuffled. A saved game keeps
     * its own seats.
     */
    public void setSeatOrder(List<String> names) {
        this.seatOrder = names == null ? new ArrayList<>() : new ArrayList<>(names);
    }

    public List<String> getSeatOrder() {
        return seatOrder == null ? Collections.emptyList() : Collections.unmodifiableList(seatOrder);
    }

    /**
     * Starts the match's games from this seed instead of a random one: the seating (unless there is a seat order), each game's random draws
     * (shuffles, coin flips) and its object ids then follow from it, so the same seed and the same decisions play the
     * same game. The n-th game of the match uses the seed plus n. Null (the default): random. A saved game keeps its
     * own seeds.
     */
    public void setGameSeed(Long gameSeed) {
        this.gameSeed = gameSeed;
    }

    public Long getGameSeed() {
        return gameSeed;
    }

    public boolean isSpectatorsAllowed() {
        return spectatorsAllowed;
    }

    public void setSpectatorsAllowed(boolean spectatorsAllowed) {
        this.spectatorsAllowed = spectatorsAllowed;
    }

    public boolean isPlaneChase() {
        return planeChase;
    }

    public void setPlaneChase(boolean planeChase) {
        this.planeChase = planeChase;
    }

    public int getQuitRatio() {
        return quitRatio;
    }

    public void setQuitRatio(int quitRatio) {
        this.quitRatio = quitRatio;
    }

    public int getMinimumRating() {
        return minimumRating;
    }

    public void setMinimumRating(int minimumRating) {
        this.minimumRating = minimumRating;
    }

    public int getEdhPowerLevel() {
        return edhPowerLevel;
    }

    public void setEdhPowerLevel(int edhPowerLevel) {
        this.edhPowerLevel = edhPowerLevel;
    }

    public boolean isRated() {
        return rated;
    }

    public void setRated(boolean rated) {
        this.rated = rated;
    }

    public Set<String> getBannedUsers() {
        return bannedUsers;
    }

    public void setBannedUsers(Set<String> bannedUsers) {
        this.bannedUsers = bannedUsers;
    }

    public ResultProtos.MatchOptionsProto toProto() {
        ResultProtos.MatchOptionsProto.Builder builder = ResultProtos.MatchOptionsProto.newBuilder()
                .setName(this.getName())
                .setLimited(this.isLimited())
                .setRated(this.isRated())
                .setWinsNeeded(this.getWinsNeeded());

        ResultProtos.SkillLevel skillLevel;
        switch (this.getSkillLevel()) {
            case BEGINNER:
            default:
                skillLevel = ResultProtos.SkillLevel.BEGINNER;
                break;
            case CASUAL:
                skillLevel = ResultProtos.SkillLevel.CASUAL;
                break;
            case SERIOUS:
                skillLevel = ResultProtos.SkillLevel.SERIOUS;
                break;
        }
        builder.setSkillLevel(skillLevel);

        return builder.build();
    }

    public void setMullgianType(MulliganType mulliganType) {
        this.mulliganType = Optional.ofNullable(mulliganType).orElse(MulliganType.GAME_DEFAULT);
    }

    public MulliganType getMulliganType() {
        return mulliganType;
    }

    public Collection<DeckCardInfo> getPerPlayerEmblemCards() {
        return perPlayerEmblemCards;
    }

    public void setPerPlayerEmblemCards(Collection<DeckCardInfo> perPlayerEmblemCards) {
        this.perPlayerEmblemCards = perPlayerEmblemCards;
    }

    public Collection<DeckCardInfo> getGlobalEmblemCards() {
        return globalEmblemCards;
    }

    public void setGlobalEmblemCards(Collection<DeckCardInfo> globalEmblemCards) {
        this.globalEmblemCards = globalEmblemCards;
    }
}
