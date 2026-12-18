package mage.gateway.command;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import mage.cards.decks.DeckCardLists;
import mage.constants.ManaType;
import mage.constants.PlayerAction;
import mage.game.timeline.TimelinePosition;

import java.util.EnumSet;
import java.util.Set;

/**
 * {@link mage.remote.interfaces.GamePlay}
 *
 * @author Alex Alvarez
 */
final class GamePlayCommands {

    /**
     * Player actions whose data is a number of turns (see GameController.sendPlayerAction)
     */
    private static final Set<PlayerAction> INTEGER_DATA = EnumSet.of(PlayerAction.ROLLBACK_TURNS);

    /**
     * Player actions whose data is a player or ability id
     */
    private static final Set<PlayerAction> UUID_DATA = EnumSet.of(
            PlayerAction.ADD_PERMISSION_TO_SEE_HAND_CARDS,
            PlayerAction.REQUEST_PERMISSION_TO_SEE_HAND_CARDS,
            PlayerAction.VIEW_LIMITED_DECK,
            PlayerAction.VIEW_SIDEBOARD,
            PlayerAction.TRIGGER_AUTO_ORDER_ABILITY_FIRST,
            PlayerAction.TRIGGER_AUTO_ORDER_ABILITY_LAST
    );

    /**
     * Player actions whose data is text (an auto-answer key or an ability's name)
     */
    private static final Set<PlayerAction> STRING_DATA = EnumSet.of(
            PlayerAction.REQUEST_AUTO_ANSWER_ID_YES,
            PlayerAction.REQUEST_AUTO_ANSWER_ID_NO,
            PlayerAction.REQUEST_AUTO_ANSWER_TEXT_YES,
            PlayerAction.REQUEST_AUTO_ANSWER_TEXT_NO,
            PlayerAction.TRIGGER_AUTO_ORDER_NAME_FIRST,
            PlayerAction.TRIGGER_AUTO_ORDER_NAME_LAST
    );

    private GamePlayCommands() {
    }

    static void register(CommandRegistry registry) {
        registry.register("startMatch", (session, args) -> session.startMatch(args.uuid("roomId"), args.uuid("tableId")));
        registry.register("watchGame", (session, args) -> session.watchGame(args.uuid("gameId")));
        registry.register("stopWatching", (session, args) -> session.stopWatching(args.uuid("gameId")));
        registry.register("sendPlayerUUID", (session, args) -> session.sendPlayerUUID(args.uuid("gameId"), args.uuid("data")));
        registry.register("sendPlayerBoolean", (session, args) -> session.sendPlayerBoolean(args.uuid("gameId"), args.bool("data")));
        registry.register("sendPlayerInteger", (session, args) -> session.sendPlayerInteger(args.uuid("gameId"), args.integer("data")));
        registry.register("sendPlayerString", (session, args) -> session.sendPlayerString(args.uuid("gameId"), args.string("data")));
        registry.register("sendPlayerManaType", (session, args) -> session.sendPlayerManaType(
                args.uuid("gameId"), args.uuid("playerId"), args.enumValue("data", ManaType.class)));
        registry.register("quitMatch", (session, args) -> session.quitMatch(args.uuid("gameId")));
        registry.register("quitTournament", (session, args) -> session.quitTournament(args.uuid("tournamentId")));
        registry.register("quitDraft", (session, args) -> session.quitDraft(args.uuid("draftId")));
        registry.register("submitDeck", (session, args) -> session.submitDeck(args.uuid("tableId"), args.object("deck", DeckCardLists.class)));
        registry.register("updateDeck", (session, args) -> session.updateDeck(args.uuid("tableId"), args.object("deck", DeckCardLists.class)));
        registry.register("setBoosterLoaded", (session, args) -> session.setBoosterLoaded(args.uuid("draftId")));
        registry.register("sendCardPick", (session, args) -> session.sendCardPick(
                args.uuid("draftId"), args.uuid("cardId"), args.uuidSet("hiddenCards")));
        registry.register("sendCardMark", (session, args) -> session.sendCardMark(args.uuid("draftId"), args.uuid("cardId")));
        registry.register("sendPlayerAction", (session, args) -> {
            PlayerAction action = args.enumValue("action", PlayerAction.class);
            return session.sendPlayerAction(action, args.uuid("gameId"), actionData(action, args));
        });
        // timeline (games with matchOptions.timelineEnabled): changes come as GAME_TIMELINE events
        registry.register("getTimeline", (session, args) -> session.getTimeline(args.uuid("gameId")));
        // the game as a saved game (JSON, see MageServer.gameExportTimeline): the result is that JSON itself
        registry.register("exportTimeline", (session, args) -> {
            String saved = session.exportTimeline(args.uuid("gameId"));
            return saved == null ? null : JsonParser.parseString(saved);
        });
        registry.register("seekTimeline", (session, args) -> session.seekTimeline(
                args.uuid("gameId"), new TimelinePosition(args.integer("branch"), args.integer("point"))));
        registry.register("holdTimeline", (session, args) -> session.holdTimeline(args.uuid("gameId"), args.bool("hold")));
    }

    /**
     * JSON loses the data's Java type, which the server checks with instanceof: restore it from the action
     */
    static Object actionData(PlayerAction action, Arguments args) {
        JsonElement data = args.raw("data");
        if (data == null) {
            return null;
        }
        if (INTEGER_DATA.contains(action)) {
            return args.integer("data");
        }
        if (UUID_DATA.contains(action)) {
            return args.uuid("data");
        }
        if (STRING_DATA.contains(action)) {
            return args.string("data");
        }
        throw new IllegalArgumentException("Player action " + action + " takes no data");
    }
}
