package mage.server.managers;

import mage.cards.decks.DeckCardLists;
import mage.constants.ManaType;
import mage.constants.PlayerAction;
import mage.players.PlayerType;
import mage.game.Game;
import mage.game.GameOptions;
import mage.server.game.GameController;
import mage.view.GameView;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public interface GameManager {
    UUID createGameSession(Game game, ConcurrentHashMap<UUID, UUID> userPlayerMap, UUID tableId, UUID choosingPlayerId, GameOptions gameOptions);

    void joinGame(UUID gameId, UUID userId);

    Optional<UUID> getChatId(UUID gameId);

    void sendPlayerUUID(UUID gameId, UUID userId, UUID data);

    void sendPlayerString(UUID gameId, UUID userId, String data);

    void sendPlayerManaType(UUID gameId, UUID playerId, UUID userId, ManaType data);

    void sendPlayerBoolean(UUID gameId, UUID userId, Boolean data);

    void sendPlayerInteger(UUID gameId, UUID userId, Integer data);

    void quitMatch(UUID gameId, UUID userId);

    void sendPlayerAction(PlayerAction playerAction, UUID gameId, UUID userId, Object data);

    /**
     * The game's timeline (see GameController.getTimeline).
     */
    mage.view.TimelineView<mage.view.TimelinePointView> getTimeline(UUID gameId, UUID userId);

    /**
     * The game as a saved game, JSON (see GameController.exportTimeline).
     */
    String exportTimeline(UUID gameId, UUID userId);

    /**
     * Asks to go to a position of the game's timeline (see GameController.seekTimeline).
     */
    mage.view.TimelineSeekStatus seekTimeline(UUID gameId, UUID userId, mage.game.timeline.TimelinePosition position);

    /**
     * Holds the game on its timeline, or ends a hold (see GameController.holdTimeline).
     */
    mage.view.TimelineSeekStatus holdTimeline(UUID gameId, UUID userId, boolean hold);

    /**
     * Lets an AI, or the user, play on (see GameController.setController).
     */
    void setController(UUID gameId, UUID userId, PlayerType playerType, int skill);

    boolean watchGame(UUID gameId, UUID userId);

    void stopWatching(UUID gameId, UUID userId);

    void cheatShow(UUID gameId, UUID userId, UUID playerId);

    void removeGame(UUID gameId);

    /**
     * Game thread, after the game's end: keeps it open until its players are done with it (see
     * GameController.stayOpenAfterEnd). Returns the users who left the game.
     */
    Set<UUID> stayOpenAfterEnd(UUID gameId);

    boolean isOpenAfterEnd(UUID gameId);

    /**
     * Ends a running game without a result, to go on with it later; returns once its thread is done with it. Not for the
     * game's own thread.
     *
     * @return the game as a saved game (SavedGameJson), null if it didn't begin yet
     */
    String suspendGame(UUID gameId);

    boolean isSuspended(UUID gameId);

    boolean saveGame(UUID gameId);

    GameView getGameView(UUID gameId, UUID playerId);

    int getNumberActiveGames();

    Map<UUID, GameController> getGameController();
}
