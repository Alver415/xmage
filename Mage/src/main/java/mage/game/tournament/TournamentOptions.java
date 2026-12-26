
package mage.game.tournament;

import mage.game.match.MatchOptions;
import mage.players.PlayerType;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author BetaSteward_at_googlemail.com
 */
public class TournamentOptions implements Serializable {

    protected String name;
    protected String tournamentType;
    protected List<PlayerType> playerTypes = new ArrayList<>();
    protected MatchOptions matchOptions;
    protected LimitedOptions limitedOptions;
    protected boolean watchingAllowed = true;
    protected boolean planeChase = false;
    protected int numberRounds;
    protected String password;
    protected int quitRatio;
    protected int minimumRating;
    protected Long tournamentSeed; // see setTournamentSeed
    protected boolean timelineEnabled; // see setTimelineEnabled
    protected String savedTournament; // see setSavedTournament

    public TournamentOptions(String name, String matchType, boolean isSingleMultiplayerGame) {
        this.name = name;
        this.matchOptions = new MatchOptions("", matchType, isSingleMultiplayerGame);
    }

    public String getName() {
        return name;
    }

    public String getTournamentType() {
        return tournamentType;
    }

    public void setTournamentType(String tournamentType) {
        this.tournamentType = tournamentType;
    }

    public List<PlayerType> getPlayerTypes() {
        return playerTypes;
    }

    public MatchOptions getMatchOptions() {
        return matchOptions;
    }

    public void setLimitedOptions(LimitedOptions limitedOptions) {
        this.limitedOptions = limitedOptions;
    }

    public LimitedOptions getLimitedOptions() {
        return limitedOptions;
    }

    public boolean isWatchingAllowed() {
        return watchingAllowed;
    }

    public void setWatchingAllowed(boolean watchingAllowed) {
        this.watchingAllowed = watchingAllowed;
    }

    public boolean isPlaneChase() {
        return planeChase;
    }

    public void setPlaneChase(boolean planeChase) {
        this.planeChase = planeChase;
        this.matchOptions.setPlaneChase(planeChase);
    }    

    public int getNumberRounds() {
        return numberRounds;
    }

    public void setNumberRounds(int numberRounds) {
        this.numberRounds = numberRounds;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public int getQuitRatio() {
        return quitRatio;
    }

    public void setQuitRatio(int quitRatio) {
        this.quitRatio = quitRatio;
    }

    /**
     * Starts the tournament from this seed instead of a random one: its packs, pairings and the start of each game then
     * follow from it. Null (the default): random.
     */
    public void setTournamentSeed(Long tournamentSeed) {
        this.tournamentSeed = tournamentSeed;
    }

    public Long getTournamentSeed() {
        return tournamentSeed;
    }

    /**
     * Players can go back to any pick, to deck building and in the game, and forward again (see TournamentTimeline). The
     * tournament stays open until its game is over and all players are done with it. For a single game with all players.
     */
    public void setTimelineEnabled(boolean timelineEnabled) {
        this.timelineEnabled = timelineEnabled;
        this.matchOptions.setTimelineEnabled(timelineEnabled);
    }

    public boolean isTimelineEnabled() {
        return timelineEnabled;
    }

    /**
     * A saved tournament (mage.game.timeline.SavedTournamentJson) to go on with: with its packs and its whole history,
     * from where it was. It needs a player for each of its seats, with the same name.
     */
    public void setSavedTournament(String savedTournament) {
        this.savedTournament = savedTournament;
    }

    public String getSavedTournament() {
        return savedTournament;
    }

    public int getMinimumRating() { return minimumRating; }

    public void setMinimumRating(int minimumRating) { this.minimumRating = minimumRating; }
}
