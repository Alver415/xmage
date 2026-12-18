package mage.gateway.command;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mage.cards.decks.DeckCardLists;
import mage.constants.PlayerAction;
import mage.game.match.MatchOptions;
import mage.game.timeline.TimelinePosition;
import mage.gateway.FakeXmage;
import mage.gateway.json.GatewayJson;
import mage.players.PlayerType;
import mage.remote.Session;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * @author Alex Alvarez
 */
public class CommandRegistryTest {

    /**
     * Session methods the gateway deliberately does not offer as commands: connection lifecycle (the sessions resource
     * does it), client-side state and logs, admin powers and cheats
     */
    private static final Set<String> NOT_COMMANDS = new HashSet<>(Arrays.asList(
            "getSessionId", "setRestoreSessionId", "getLastError", "getServerHost",
            "sendAuthRegister", "sendAuthSendTokenToEmail", "sendAuthResetPassword",
            "connectStart", "connectAbort", "connectStop", "connectReconnect", "ping", "isConnected",
            "sendAdminDisconnectUser", "sendAdminEndUserSession", "sendAdminMuteUserChat", "sendAdminActivateUser",
            "sendAdminToggleActivateUser", "sendAdminLockUser", "sendBroadcastMessage",
            "setJsonLogActive", "isJsonLogActive", "appendJsonLog",
            "cheatShow"
    ));

    private static final UUID ROOM = new UUID(1, 1);
    private static final UUID TABLE = new UUID(1, 2);
    private static final UUID GAME = new UUID(1, 3);

    private final Gson gson = GatewayJson.create();
    private final CommandRegistry registry = CommandRegistry.standard();
    private final FakeXmage xmage = new FakeXmage();
    private final Session session = xmage.create(null);

    private Object run(String name, String json) throws Exception {
        Command command = registry.get(name);
        assertThat(command).as(name).isNotNull();
        JsonObject args = JsonParser.parseString(json).getAsJsonObject();
        return command.execute(session, new Arguments(args, gson));
    }

    @Test
    public void offersEverySessionMethodExceptTheDeliberateExclusions() {
        Set<String> methods = new TreeSet<>();
        for (Method method : Session.class.getMethods()) {
            methods.add(method.getName());
        }
        Set<String> expected = new TreeSet<>(methods);
        expected.removeAll(NOT_COMMANDS);
        assertThat(registry.names()).containsExactlyElementsOf(expected);
        assertThat(methods).containsAll(NOT_COMMANDS);
    }

    @Test
    public void decodesArgumentsAndCallsTheMethod() throws Exception {
        run("joinChat", "{\"chatId\":\"" + ROOM + "\"}");
        assertThat(xmage.last("joinChat")).containsExactly(ROOM);

        run("swapSeats", "{\"roomId\":\"" + ROOM + "\",\"tableId\":\"" + TABLE + "\",\"seatNum1\":0,\"seatNum2\":2}");
        assertThat(xmage.last("swapSeats")).containsExactly(ROOM, TABLE, 0, 2);

        run("joinTable", "{\"roomId\":\"" + ROOM + "\",\"tableId\":\"" + TABLE + "\",\"playerName\":\"alice\","
                + "\"playerType\":\"HUMAN\",\"deckList\":{\"name\":\"Elves\",\"cards\":[{\"cardName\":\"Forest\","
                + "\"setCode\":\"DMU\",\"cardNumber\":\"274\",\"amount\":20}]}}");
        Object[] join = xmage.last("joinTable");
        assertThat(join[3]).isEqualTo(PlayerType.HUMAN);
        assertThat(join[4]).isEqualTo(1);
        DeckCardLists deck = (DeckCardLists) join[5];
        assertThat(deck.getName()).isEqualTo("Elves");
        assertThat(deck.getCards().get(0).getAmount()).isEqualTo(20);
        assertThat(deck.getSideboard()).isEmpty();
        assertThat(join[6]).isNull();

        run("removeTable", "{\"tableId\":\"" + TABLE + "\"}");
        assertThat(xmage.last("removeTable")).containsExactly(TABLE);
        run("removeTable", "{\"roomId\":\"" + ROOM + "\",\"tableId\":\"" + TABLE + "\"}");
        assertThat(xmage.last("removeTable")).containsExactly(ROOM, TABLE);

        assertThat(run("getMainRoomId", "{}")).isEqualTo(FakeXmage.MAIN_ROOM);
    }

    @Test
    public void restoresTheJavaTypeOfPlayerActionData() throws Exception {
        String game = "\"gameId\":\"" + GAME + "\"";
        run("sendPlayerAction", "{\"action\":\"ROLLBACK_TURNS\"," + game + ",\"data\":2}");
        assertThat(xmage.last("sendPlayerAction")).containsExactly(PlayerAction.ROLLBACK_TURNS, GAME, 2);

        run("sendPlayerAction", "{\"action\":\"VIEW_SIDEBOARD\"," + game + ",\"data\":\"" + ROOM + "\"}");
        assertThat(xmage.last("sendPlayerAction")[2]).isEqualTo(ROOM);

        run("sendPlayerAction", "{\"action\":\"REQUEST_AUTO_ANSWER_TEXT_YES\"," + game + ",\"data\":\"Draw a card?\"}");
        assertThat(xmage.last("sendPlayerAction")[2]).isEqualTo("Draw a card?");

        run("sendPlayerAction", "{\"action\":\"PASS_PRIORITY_UNTIL_NEXT_TURN\"," + game + "}");
        assertThat(xmage.last("sendPlayerAction")[2]).isNull();

        assertThatThrownBy(() -> run("sendPlayerAction", "{\"action\":\"CONCEDE\"," + game + ",\"data\":1}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("takes no data");
        assertThatThrownBy(() -> run("sendPlayerAction", "{\"action\":\"SHOUT\"," + game + "}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("must be one of");
    }

    @Test
    public void timelineCommands() throws Exception {
        String game = "\"gameId\":\"" + GAME + "\"";
        run("getTimeline", "{" + game + "}");
        assertThat(xmage.last("getTimeline")).containsExactly(GAME);

        // the saved game is the result itself, not a string holding it
        Object saved = run("exportTimeline", "{" + game + "}");
        assertThat(xmage.last("exportTimeline")).containsExactly(GAME);
        assertThat(saved).isInstanceOf(com.google.gson.JsonObject.class);
        assertThat(((com.google.gson.JsonObject) saved).get("savedGame").getAsInt()).isEqualTo(1);

        run("seekTimeline", "{" + game + ",\"branch\":1,\"point\":7}");
        assertThat(xmage.last("seekTimeline")).containsExactly(GAME, new TimelinePosition(1, 7));

        assertThatThrownBy(() -> run("seekTimeline", "{" + game + ",\"branch\":1}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("Missing argument 'point'");
    }

    @Test
    public void refusesMissingAndMalformedArguments() {
        assertThatThrownBy(() -> run("joinChat", "{}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("Missing argument 'chatId'");
        assertThatThrownBy(() -> run("joinChat", "{\"chatId\":\"not-a-uuid\"}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("Argument 'chatId' must be a UUID");
        assertThatThrownBy(() -> run("sendPlayerInteger", "{\"gameId\":\"" + GAME + "\",\"data\":1.5}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("Argument 'data' must be a whole number");
        assertThatThrownBy(() -> run("sendPlayerBoolean", "{\"gameId\":\"" + GAME + "\",\"data\":\"yes\"}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("Argument 'data' must be true or false");
        assertThatThrownBy(() -> run("sendChatMessage", "{\"chatId\":\"" + ROOM + "\",\"message\":{}}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("Argument 'message' must be a string");
        assertThat(xmage.calls).isEmpty();
    }

    @Test
    public void validatesMatchOptionsAndKeepsXmageDefaults() throws Exception {
        String options = "\"name\":\"Duel\",\"gameType\":\"Two Player Duel\",\"deckType\":\"Constructed - Vintage\","
                + "\"winsNeeded\":1,\"playerTypes\":[\"HUMAN\",\"COMPUTER_MAD\"]";
        run("createTable", "{\"roomId\":\"" + ROOM + "\",\"matchOptions\":{" + options + "}}");
        MatchOptions created = (MatchOptions) xmage.last("createTable")[1];
        assertThat(created.getGameType()).isEqualTo("Two Player Duel");
        assertThat(created.getPlayerTypes()).containsExactly(PlayerType.HUMAN, PlayerType.COMPUTER_MAD);

        assertThatThrownBy(() -> run("createTable", "{\"roomId\":\"" + ROOM + "\",\"matchOptions\":{\"name\":\"Duel\"}}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("matchOptions.gameType");
        assertThatThrownBy(() -> run("createTable", "{\"roomId\":\"" + ROOM + "\",\"matchOptions\":{"
                + options.replace("\"winsNeeded\":1", "\"winsNeeded\":0") + "}}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("winsNeeded");
        assertThatThrownBy(() -> run("createTable", "{\"roomId\":\"" + ROOM + "\",\"matchOptions\":{"
                + options.replace("\"COMPUTER_MAD\"", "\"ROBOT\"") + "}}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("playerTypes");
    }

    @Test
    public void refusesDuplicateNames() {
        CommandRegistry fresh = new CommandRegistry().register("ping", (s, a) -> null);
        assertThatThrownBy(() -> fresh.register("ping", (s, a) -> null)).isInstanceOf(IllegalStateException.class);
        assertThat(fresh.get("nothing")).isNull();
    }
}
