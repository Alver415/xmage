
package mage.remote.interfaces;

import java.util.Set;
import java.util.UUID;
import mage.cards.decks.DeckCardLists;
import mage.constants.ManaType;
import mage.constants.PlayerAction;
import mage.view.DraftPickView;

/**
 * @author noxx
 */
public interface GamePlay {

    boolean startMatch(UUID roomId, UUID tableId);

    boolean watchGame(UUID gameId);

    boolean stopWatching(UUID gameId);

    boolean sendPlayerUUID(UUID gameId, UUID data);

    boolean sendPlayerBoolean(UUID gameId, boolean data);

    boolean sendPlayerInteger(UUID gameId, int data);

    boolean sendPlayerString(UUID gameId, String data);

    boolean sendPlayerManaType(UUID gameId, UUID playerId, ManaType data);

    boolean quitMatch(UUID gameId);

    boolean quitTournament(UUID tournamentId);

    boolean quitDraft(UUID draftId);

    boolean submitDeck(UUID tableId, DeckCardLists deck);

    boolean updateDeck(UUID tableId, DeckCardLists deck);

    boolean setBoosterLoaded(UUID draftId);
    
    DraftPickView sendCardPick(UUID draftId, UUID cardId, Set<UUID> hiddenCards);
    DraftPickView sendCardMark(UUID draftId, UUID cardId);

    /**
     * magenoxx:
     *   it should be done separately as sendPlayer* methods calls are injected into the game flow
     *   - this is similar to concedeGame method
     * 
     * This method sends player actions for a game
     * priority handling, undo
     *
     * @param passPriorityAction
     * @param gameId
     * @param data
     * @return
     */
    boolean sendPlayerAction(PlayerAction passPriorityAction, UUID gameId, Object data);

    /**
     * Whole history of a game with MatchOptions.timelineEnabled (see TimelineView); null on error (reported).
     */
    mage.view.TimelineView<mage.view.TimelinePointView> getTimeline(UUID gameId);

    /**
     * The game as a saved game, JSON (see MageServer.gameExportTimeline); null on error (reported, with the reason).
     */
    String exportTimeline(UUID gameId);

    /**
     * Asks to go to a position of the game's timeline: STARTED, or WAITING_FOR_PERMISSION of the other players;
     * null on error (reported, with the reason).
     */
    mage.view.TimelineSeekStatus seekTimeline(UUID gameId, mage.game.timeline.TimelinePosition position);

    /**
     * Holds the game on its timeline (hold true), or ends a hold (false): STARTED, or WAITING_FOR_PERMISSION of the
     * other players; null on error (reported, with the reason).
     */
    mage.view.TimelineSeekStatus holdTimeline(UUID gameId, boolean hold);

    // the same of a tournament with TournamentOptions.timelineEnabled, see MageServer.tournamentGetTimeline and so on;
    // null or false on error (reported, with the reason)

    mage.view.TimelineView<mage.view.TournamentPointView> getTournamentTimeline(UUID tournamentId);

    String exportTournamentTimeline(UUID tournamentId);

    mage.view.TimelineSeekStatus holdTournamentTimeline(UUID tournamentId, boolean hold);

    boolean answerTournamentHold(UUID tournamentId, boolean accept);

    boolean seekTournamentTimeline(UUID tournamentId, mage.game.timeline.TimelinePosition position);

    /**
     * Lets an AI play on for this player, or plays on themselves (type HUMAN), see MageServer.gameSetController. False on
     * error (reported, with the reason).
     */
    boolean setController(UUID gameId, mage.players.PlayerType playerType, int skill);

}
