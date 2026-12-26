
package mage.game.tournament;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import mage.cards.ExpansionSet;
import mage.cards.decks.Deck;
import mage.game.draft.Draft;
import mage.game.events.Listener;
import mage.game.events.PlayerQueryEvent;
import mage.game.events.TableEvent;
import mage.game.result.ResultProtos.TourneyProto;
import mage.game.timeline.TournamentTimeline;
import mage.players.Player;
import mage.players.PlayerType;

/**
 *
 * @author BetaSteward_at_googlemail.com
 */
public interface Tournament {

    UUID getId();

    void addPlayer(Player player, PlayerType playerType);

    void removePlayer(UUID playerId);

    /**
     * Another player takes a player's place, with all of its history
     */
    void replacePlayer(UUID playerId, Player newPlayer, PlayerType playerType);

    TournamentPlayer getPlayer(UUID playerId);

    Collection<TournamentPlayer> getPlayers();

    Collection<Round> getRounds();

    List<ExpansionSet> getSets();

    void updateResults();

    void setBoosterInfo(String setInfo);

    /**
     * Gives back a String that shows the included sets (e.g. "3xRTR" or "1xDGM
     * 1xGTC 1xRTR") or cube name
     *
     * @return String
     */
    String getBoosterInfo();

    /**
     * Whether decks are taken now: the players build them, and nobody holds the tournament or goes somewhere else.
     */
    boolean isConstructing();

    /**
     * A player's deck to play with. Ignored while decks aren't taken, see isConstructing.
     */
    void submitDeck(UUID playerId, Deck deck);

    void updateDeck(UUID playerId, Deck deck, boolean ignoreMainBasicLands);

    /**
     * As submitDeck, for a player whose time is over.
     */
    void autoSubmit(UUID playerId, Deck deck);

    boolean allJoined();

    boolean isDoneConstructing();

    void quit(UUID playerId);

    void leave(UUID playerId);

    /**
     * Plays the whole tournament on the caller's thread: draft or packs, deck building, games. Returns once it is over.
     */
    void start();

    /**
     * The tournament's history: its picks and decks, and where in it the tournament is
     */
    TournamentTimeline getTimeline();

    /**
     * The tournament as a saved one (SavedTournamentJson), from any thread
     *
     * @param runningGame the game it is in as a saved game, null if it isn't in one
     */
    String save(String xmageVersion, String runningGame);

    void addTableEventListener(Listener<TableEvent> listener);

    void addPlayerQueryEventListener(Listener<PlayerQueryEvent> listener);

    void fireConstructEvent(UUID playerId);

    TournamentOptions getOptions();

    // tournament times
    void setStartTime();

    Date getStartTime();

    Date getEndTime();

    Date getStepStartTime();

    void setStepStartTime(Date date);

    // tournament type
    TournamentType getTournamentType();

    void setTournamentType(TournamentType tournamentType);

    // tournamentState
    String getTournamentState();

    void setTournamentState(String tournamentState);

    int getNumberRounds();

    void cleanUpOnTournamentEnd();

    boolean isAbort();

    void setAbort(boolean abort);

    Draft getDraft();

    TourneyProto toProto();
}
