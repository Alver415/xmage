package mage.interfaces;

import mage.MageException;
import mage.cards.decks.DeckCardLists;
import mage.constants.ManaType;
import mage.constants.PlayerAction;
import mage.game.GameException;
import mage.game.match.MatchOptions;
import mage.game.tournament.TournamentOptions;
import mage.players.PlayerType;
import mage.players.net.UserData;
import mage.utils.MageVersion;
import mage.view.*;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Network: server side commands to process from a client
 *
 * @author BetaSteward_at_googlemail.com, JayDi85
 */
public interface MageServer {

    // registers a user to the user DB.
    boolean authRegister(String sessionId, String userName, String password, String email) throws MageException;

    boolean authSendTokenToEmail(String sessionId, String email) throws MageException;

    boolean authResetPassword(String sessionId, String email, String authToken, String password) throws MageException;

    boolean connectUser(String userName, String password, String sessionId, String restoreSessionId, MageVersion version, String userIdStr) throws MageException;

    boolean connectAdmin(String password, String sessionId, MageVersion version) throws MageException;

    boolean connectSetUserData(String sessionId, UserData userData, String clientVersion, String userIdStr) throws MageException;

    boolean ping(String sessionId, String pingInfo) throws MageException;
    
    void serverAddFeedbackMessage(String sessionId, String username, String title, String type, String message, String email) throws MageException;

    Object serverGetPromotionMessages(String sessionId) throws MageException;

    ServerState getServerState() throws MageException; // TODO: need stable update process, so rename it after few releases

    // TODO: miss session
    UUID serverGetMainRoomId() throws MageException;

    // TODO: miss session
    List<RoomUsersView> roomGetUsers(UUID roomId) throws MageException;

    // TODO: miss session
    List<MatchView> roomGetFinishedMatches(UUID roomId) throws MageException;

    TableView roomCreateTable(String sessionId, UUID roomId, MatchOptions matchOptions) throws MageException;

    TableView roomCreateTournament(String sessionId, UUID roomId, TournamentOptions tournamentOptions) throws MageException;

    boolean roomJoinTable(String sessionId, UUID roomId, UUID tableId, String name, PlayerType playerType, int skill, DeckCardLists deckList, String password) throws MageException, GameException;

    boolean roomJoinTournament(String sessionId, UUID roomId, UUID tableId, String name, PlayerType playerType, int skill, DeckCardLists deckList, String password) throws MageException, GameException;

    boolean deckSubmit(String sessionId, UUID tableId, DeckCardLists deckList) throws MageException, GameException;

    void deckSave(String sessionId, UUID tableId, DeckCardLists deckList) throws MageException, GameException;

    boolean roomWatchTable(String sessionId, UUID roomId, UUID tableId) throws MageException;

    boolean roomWatchTournament(String sessionId, UUID tableId) throws MageException;

    boolean roomLeaveTableOrTournament(String sessionId, UUID roomId, UUID tableId) throws MageException;

    void tableSwapSeats(String sessionId, UUID roomId, UUID tableId, int seatNum1, int seatNum2) throws MageException;

    void tableRemove(String sessionId, UUID roomId, UUID tableId) throws MageException;

    boolean tableIsOwner(String sessionId, UUID roomId, UUID tableId) throws MageException;

    // TODO: miss session
    TableView roomGetTableById(UUID roomId, UUID tableId) throws MageException;

    // TODO: miss session
    List<TableView> roomGetAllTables(UUID roomId) throws MageException;

    // TODO: miss session
    void chatSendMessage(UUID chatId, String userName, String message) throws MageException;

    void chatJoin(UUID chatId, String sessionId, String userName) throws MageException;

    void chatLeave(UUID chatId, String sessionId) throws MageException;

    // TODO: miss session
    UUID chatFindByGame(UUID gameId) throws MageException;

    // TODO: miss session
    UUID chatFindByTable(UUID tableId) throws MageException;

    // TODO: miss session
    UUID chatFindByTournament(UUID tournamentId) throws MageException;

    // TODO: miss session
    UUID chatFindByRoom(UUID roomId) throws MageException;

    boolean matchStart(String sessionId, UUID roomId, UUID tableId) throws MageException;

    void matchQuit(UUID gameId, String sessionId) throws MageException;

    void gameJoin(UUID gameId, String sessionId) throws MageException;

    boolean gameWatchStart(UUID gameId, String sessionId) throws MageException;

    void gameWatchStop(UUID gameId, String sessionId) throws MageException;

    void sendPlayerUUID(UUID gameId, String sessionId, UUID data) throws MageException;

    void sendPlayerString(UUID gameId, String sessionId, String data) throws MageException;

    void sendPlayerBoolean(UUID gameId, String sessionId, Boolean data) throws MageException;

    void sendPlayerInteger(UUID gameId, String sessionId, Integer data) throws MageException;

    void sendPlayerManaType(UUID gameId, UUID playerId, String sessionId, ManaType data) throws MageException;

    // priority, undo, concede, mana pool
    void sendPlayerAction(PlayerAction playerAction, UUID gameId, String sessionId, Object data) throws MageException;

    // timeline: whole history of a game with MatchOptions.timelineEnabled, see mage.view.TimelineView

    /**
     * The game's timeline, for its players and watchers. Kept up to date by GAME_TIMELINE callbacks.
     */
    mage.view.TimelineView<mage.view.TimelinePointView> gameGetTimeline(UUID gameId, String sessionId) throws MageException;

    /**
     * The game as a saved game, for one of its players: JSON with the XMage version, the seats (names and decks, in
     * turn order) and the whole timeline (mage.game.timeline.TimelineRecordJson). A new match loads it with
     * MatchOptions.setSavedGame.
     *
     * @throws MageException with the reason, if the user is not a player of the game or it can't be saved now
     */
    String gameExportTimeline(UUID gameId, String sessionId) throws MageException;

    /**
     * A player asks to go to a position of the game's timeline (back, or forward along a branch). As a turn rollback:
     * the player must have priority, and the other human players are asked to accept.
     *
     * @throws MageException with the reason, if the position doesn't exist or the seek isn't possible now
     */
    mage.view.TimelineSeekStatus gameSeekTimeline(UUID gameId, String sessionId, mage.game.timeline.TimelinePosition position) throws MageException;

    /**
     * A player holds the game (hold true), to go back and forth on its timeline without asking each time: the game
     * waits before its next decision, for every player, until a player ends the hold (hold false). The other human
     * players accept a hold first, as a seek.
     *
     * @throws MageException with the reason, if it isn't possible now
     */
    mage.view.TimelineSeekStatus gameHoldTimeline(UUID gameId, String sessionId, boolean hold) throws MageException;

    /**
     * A player lets an AI play on for them, or another AI than now, or plays on themselves (type HUMAN), at their next
     * decision: at once if they are making one. The user stays the player's: they see the game and can take it back.
     *
     * @param skill the AI's, unused for a person
     * @throws MageException with the reason, if it isn't possible now
     */
    void gameSetController(UUID gameId, String sessionId, PlayerType playerType, int skill) throws MageException;

    DraftPickView sendDraftCardPick(UUID draftId, String sessionId, UUID cardId, Set<UUID> hiddenCards) throws MageException;

    void sendDraftCardMark(UUID draftId, String sessionId, UUID cardId) throws MageException;

    boolean tournamentStart(String sessionId, UUID roomId, UUID tableId) throws MageException;

    void tournamentJoin(UUID draftId, String sessionId) throws MageException;

    void tournamentQuit(UUID tournamentId, String sessionId) throws MageException;

    // timeline: whole history of a tournament with TournamentOptions.timelineEnabled, see mage.view.TimelineView

    /**
     * The tournament's timeline, for its players, each with their own picks. Kept up to date by TOURNAMENT_TIMELINE
     * callbacks.
     */
    mage.view.TimelineView<mage.view.TournamentPointView> tournamentGetTimeline(UUID tournamentId, String sessionId) throws MageException;

    /**
     * The tournament as a saved one, for one of its players: JSON (mage.game.timeline.SavedTournamentJson). A new
     * tournament loads it with TournamentOptions.setSavedTournament.
     *
     * @throws MageException with the reason, if the user is not a player of the tournament or it can't be saved now
     */
    String tournamentExportTimeline(UUID tournamentId, String sessionId) throws MageException;

    /**
     * A player holds the tournament (hold true), to go back and forth on its timeline: nobody picks, builds or plays
     * until a player ends the hold (hold false). The other human players accept a hold first (tournamentAnswerHold). Its
     * game is held with it, and the other way round: holding the game (gameHoldTimeline) is the same there.
     *
     * @throws MageException with the reason, if it isn't possible now
     */
    mage.view.TimelineSeekStatus tournamentHoldTimeline(UUID tournamentId, String sessionId, boolean hold) throws MageException;

    /**
     * Answers another player's request to hold the tournament (TOURNAMENT_TIMELINE, SEEK_REQUESTED).
     */
    void tournamentAnswerHold(UUID tournamentId, String sessionId, boolean accept) throws MageException;

    /**
     * The player holding the tournament goes to a position of its timeline: everybody gets what they had there, and once
     * the hold ends they all decide again from there. A game it leaves is kept, and goes on when it comes back to it.
     *
     * @throws MageException with the reason, if the position doesn't exist or the seek isn't possible now
     */
    void tournamentSeekTimeline(UUID tournamentId, String sessionId, mage.game.timeline.TimelinePosition position) throws MageException;

    // TODO: miss session
    TournamentView tournamentFindById(UUID tournamentId) throws MageException;

    void draftJoin(UUID draftId, String sessionId) throws MageException;

    void draftQuit(UUID draftId, String sessionId) throws MageException;

    void draftSetBoosterLoaded(UUID draftId, String sessionId) throws MageException;

    void replayInit(UUID gameId, String sessionId) throws MageException;

    void replayStart(UUID gameId, String sessionId) throws MageException;

    void replayStop(UUID gameId, String sessionId) throws MageException;

    void replayNext(UUID gameId, String sessionId) throws MageException;

    void replayPrevious(UUID gameId, String sessionId) throws MageException;

    void replaySkipForward(UUID gameId, String sessionId, int moves) throws MageException;

    void cheatShow(UUID gameId, String sessionId, UUID playerId) throws MageException;

    List<UserView> adminGetUsers(String sessionId) throws MageException;

    void adminDisconnectUser(String sessionId, String userSessionId) throws MageException;

    void adminEndUserSession(String sessionId, String userSessionId) throws MageException;

    void adminMuteUser(String sessionId, String userName, long durationMinutes) throws MageException;

    void adminLockUser(String sessionId, String userName, long durationMinutes) throws MageException;

    void adminActivateUser(String sessionId, String userName, boolean active) throws MageException;
    
    void adminToggleActivateUser(String sessionId, String userName) throws MageException;

    void adminTableRemove(String sessionId, UUID tableId) throws MageException;

    void adminSendBroadcastMessage(String sessionId, String message) throws MageException;
}
