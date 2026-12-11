package mage.gateway;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mage.cards.decks.DeckCardInfo;
import mage.cards.decks.DeckCardLists;
import mage.cards.decks.DeckValidatorError;
import mage.cards.decks.DeckValidatorErrorType;
import mage.gateway.library.Library;
import mage.interfaces.callback.ClientCallback;
import mage.interfaces.callback.ClientCallbackMethod;
import mage.remote.Connection;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The gateway over real HTTP, in front of a fake XMage client session
 *
 * @author Alex Alvarez
 */
public class GatewayServerTest {

    private final FakeXmage xmage = new FakeXmage();
    private Library library;
    private GatewayServer gateway;

    private static final class Response {
        final int status;
        final String body;

        Response(int status, String body) {
            this.status = status;
            this.body = body;
        }

        JsonObject json() {
            return JsonParser.parseString(body).getAsJsonObject();
        }
    }

    private void start(GatewayConfig.Builder config) throws IOException {
        gateway = GatewayServer.start(config.port(0).server("xmage.test", 17171).build(), xmage::create, library);
    }

    @AfterEach
    public void stop() {
        if (gateway != null) {
            gateway.close();
        }
    }

    private Response call(String method, String path, String body, String... headers) throws IOException {
        URL url = new URL("http://127.0.0.1:" + gateway.getAddress().getPort() + path);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod(method);
        for (int i = 0; i + 1 < headers.length; i += 2) {
            connection.setRequestProperty(headers[i], headers[i + 1]);
        }
        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body.getBytes(StandardCharsets.UTF_8));
            }
        }
        int status = connection.getResponseCode();
        InputStream in = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
        return new Response(status, in == null ? "" : read(in));
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        while ((read = in.read(buffer)) != -1) {
            bytes.write(buffer, 0, read);
        }
        in.close();
        return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
    }

    /**
     * A request with headers HttpURLConnection won't set (Host, Origin); returns the status line and headers
     */
    private String raw(String method, String path, String... headers) throws IOException {
        try (Socket socket = new Socket("127.0.0.1", gateway.getAddress().getPort())) {
            StringBuilder request = new StringBuilder(method + ' ' + path + " HTTP/1.1\r\n");
            for (String header : headers) {
                request.append(header).append("\r\n");
            }
            request.append("Connection: close\r\n\r\n");
            socket.getOutputStream().write(request.toString().getBytes(StandardCharsets.UTF_8));
            return read(socket.getInputStream());
        }
    }

    private String openSession() throws IOException {
        Response created = call("POST", "/v1/sessions", "{\"username\":\"alice\",\"password\":\"pw\"}");
        assertThat(created.status).isEqualTo(201);
        return created.json().get("sessionId").getAsString();
    }

    @Test
    public void reportsHealthAndListsCommands() throws Exception {
        start(GatewayConfig.builder());
        Response health = call("GET", "/v1/health", null);
        assertThat(health.status).isEqualTo(200);
        assertThat(health.json().get("status").getAsString()).isEqualTo("ok");
        assertThat(health.json().get("server").getAsString()).isEqualTo("xmage.test:17171");

        Response commands = call("GET", "/v1/commands", null);
        assertThat(commands.json().getAsJsonArray("commands").toString()).contains("\"joinTable\"", "\"sendPlayerAction\"");
    }

    @Test
    public void opensSessionsRunsCommandsAndClosesSessions() throws Exception {
        start(GatewayConfig.builder());
        String id = openSession();
        Connection connection = (Connection) xmage.last("connectStart")[0];
        assertThat(connection.getHost()).isEqualTo("xmage.test");
        assertThat(connection.getPort()).isEqualTo(17171);
        assertThat(connection.getUsername()).isEqualTo("alice");
        assertThat(connection.getUserData()).isNotNull();

        Response room = call("POST", "/v1/sessions/" + id + "/commands/getMainRoomId", "{}");
        assertThat(room.status).isEqualTo(200);
        assertThat(room.json().get("result").getAsString()).isEqualTo(FakeXmage.MAIN_ROOM.toString());
        assertThat(room.json().getAsJsonArray("messages")).isEmpty();

        Response table = call("POST", "/v1/sessions/" + id + "/commands/getTable",
                "{\"roomId\":\"" + UUID.randomUUID() + "\",\"tableId\":\"" + UUID.randomUUID() + "\"}");
        assertThat(table.json().get("result").isJsonNull()).isTrue();

        Response described = call("GET", "/v1/sessions/" + id, null);
        assertThat(described.json().get("userName").getAsString()).isEqualTo("alice");
        assertThat(described.json().get("connected").getAsBoolean()).isTrue();

        assertThat(call("DELETE", "/v1/sessions/" + id, null).status).isEqualTo(204);
        assertThat(xmage.calls).contains("connectStop");
        Response gone = call("POST", "/v1/sessions/" + id + "/commands/getMainRoomId", "{}");
        assertThat(gone.status).isEqualTo(404);
        assertThat(gone.json().get("code").getAsString()).isEqualTo("unknown_session");
    }

    @Test
    public void reportsWhyXmageRefusedALogin() throws Exception {
        start(GatewayConfig.builder());
        xmage.acceptLogins = false;
        Response refused = call("POST", "/v1/sessions", "{\"username\":\"alice\"}");
        assertThat(refused.status).isEqualTo(502);
        assertThat(refused.json().get("code").getAsString()).isEqualTo("connect_failed");
        assertThat(refused.json().get("message").getAsString()).contains("Wrong password");
        assertThat(xmage.calls).contains("connectStop");
    }

    @Test
    public void mapsBadRequestsToClearErrors() throws Exception {
        start(GatewayConfig.builder());
        String id = openSession();
        assertError(call("POST", "/v1/sessions/" + id + "/commands/cheatShow", "{}"), 404, "unknown_command");
        assertError(call("POST", "/v1/sessions/" + id + "/commands/joinChat", "{}"), 400, "bad_request");
        assertError(call("POST", "/v1/sessions/" + id + "/commands/joinChat", "[1"), 400, "bad_request");
        assertError(call("GET", "/v1/sessions/" + id + "/commands/joinChat", null), 405, "method_not_allowed");
        assertError(call("GET", "/v1/nothing", null), 404, "not_found");
        assertError(call("POST", "/v1/sessions", "{}"), 400, "bad_request");
    }

    private static void assertError(Response response, int status, String code) {
        assertThat(response.status).as(response.body).isEqualTo(status);
        assertThat(response.json().get("code").getAsString()).isEqualTo(code);
        assertThat(response.json().has("message")).isTrue();
    }

    @Test
    public void longPollsEventsAfterAPoint() throws Exception {
        start(GatewayConfig.builder());
        String id = openSession();
        UUID chat = UUID.randomUUID();
        xmage.client.onCallback(new ClientCallback(ClientCallbackMethod.CHATMESSAGE, chat, "hello"));

        Response all = call("GET", "/v1/sessions/" + id + "/events?after=0&wait=0", null);
        JsonArray events = all.json().getAsJsonArray("events");
        assertThat(events).hasSize(2);
        assertThat(events.get(0).getAsJsonObject().get("event").getAsString()).isEqualTo("gateway.connected");
        JsonObject chatEvent = events.get(1).getAsJsonObject();
        assertThat(chatEvent.get("id").getAsLong()).isEqualTo(2);
        assertThat(chatEvent.get("event").getAsString()).isEqualTo("CHATMESSAGE");
        JsonObject data = chatEvent.getAsJsonObject("data");
        assertThat(data.get("method").getAsString()).isEqualTo("CHATMESSAGE");
        assertThat(data.get("objectId").getAsString()).isEqualTo(chat.toString());
        // the callback's data arrives compressed and is unpacked as XMage's client does
        assertThat(data.get("data").getAsString()).isEqualTo("hello");
        assertThat(all.json().get("lastEventId").getAsLong()).isEqualTo(2);

        Response none = call("GET", "/v1/sessions/" + id + "/events?after=2&wait=0", null);
        assertThat(none.json().getAsJsonArray("events")).isEmpty();
        assertThat(none.json().get("lastEventId").getAsLong()).isEqualTo(2);
    }

    @Test
    public void streamsEventsAndResumesFromLastEventId() throws Exception {
        start(GatewayConfig.builder());
        String id = openSession();
        xmage.client.onCallback(new ClientCallback(ClientCallbackMethod.START_GAME, UUID.randomUUID(), "start"));

        List<String> fresh = stream(id, null, 2);
        assertThat(fresh).containsExactly("1 gateway.connected", "2 START_GAME");

        xmage.client.onCallback(new ClientCallback(ClientCallbackMethod.CHATMESSAGE, UUID.randomUUID(), "later"));
        List<String> resumed = stream(id, "2", 1);
        assertThat(resumed).containsExactly("3 CHATMESSAGE");
    }

    @Test
    public void refusesToResumeFromEventsThatAreGone() throws Exception {
        start(GatewayConfig.builder().eventLogSize(2));
        String id = openSession();
        for (int i = 0; i < 5; i++) {
            xmage.client.onCallback(new ClientCallback(ClientCallbackMethod.CHATMESSAGE, UUID.randomUUID(), "m" + i));
        }
        assertError(call("GET", "/v1/sessions/" + id + "/events", null, "Last-Event-ID", "1"), 410, "events_gone");
        assertError(call("GET", "/v1/sessions/" + id + "/events?after=1&wait=0", null), 410, "events_gone");
        // a new reader without a resume point gets what is kept
        assertThat(stream(id, null, 2)).containsExactly("5 CHATMESSAGE", "6 CHATMESSAGE");
    }

    /**
     * Reads {@code count} events from the stream as "id name"
     */
    private List<String> stream(String id, String lastEventId, int count) throws IOException {
        URL url = new URL("http://127.0.0.1:" + gateway.getAddress().getPort() + "/v1/sessions/" + id + "/events");
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setReadTimeout(5000);
        connection.setRequestProperty("Accept", "text/event-stream");
        if (lastEventId != null) {
            connection.setRequestProperty("Last-Event-ID", lastEventId);
        }
        assertThat(connection.getResponseCode()).isEqualTo(200);
        assertThat(connection.getContentType()).startsWith("text/event-stream");
        List<String> events = new ArrayList<>();
        BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));
        String eventId = null;
        String line;
        while (events.size() < count && (line = reader.readLine()) != null) {
            if (line.startsWith("id: ")) {
                eventId = line.substring(4);
            } else if (line.startsWith("event: ")) {
                events.add(eventId + ' ' + line.substring(7));
            } else if (line.startsWith("data: ")) {
                assertThat(JsonParser.parseString(line.substring(6)).isJsonObject()).isTrue();
            }
        }
        connection.disconnect();
        return events;
    }

    @Test
    public void onLoopbackRefusesOtherHostNamesAndUnknownOrigins() throws Exception {
        start(GatewayConfig.builder().allowedOrigin("http://localhost:5173"));
        assertThat(raw("GET", "/v1/health", "Host: 127.0.0.1")).startsWith("HTTP/1.1 200");
        assertThat(raw("GET", "/v1/health", "Host: localhost:17180")).startsWith("HTTP/1.1 200");
        assertThat(raw("GET", "/v1/health", "Host: [::1]:17180")).startsWith("HTTP/1.1 200");
        assertThat(raw("GET", "/v1/health", "Host: attacker.example")).startsWith("HTTP/1.1 403").contains("forbidden_host");
        assertThat(raw("GET", "/v1/health", "Host: localhost", "Origin: https://attacker.example"))
                .startsWith("HTTP/1.1 403").contains("forbidden_origin");

        String allowed = raw("GET", "/v1/health", "Host: localhost", "Origin: http://localhost:5173");
        // header names are case-insensitive, and the JDK server writes its own case
        assertThat(allowed).startsWith("HTTP/1.1 200").containsIgnoringCase("Access-Control-Allow-Origin: http://localhost:5173");
        String preflight = raw("OPTIONS", "/v1/sessions", "Host: localhost", "Origin: http://localhost:5173",
                "Access-Control-Request-Method: POST");
        assertThat(preflight).startsWith("HTTP/1.1 204").containsIgnoringCase("Access-Control-Allow-Methods: GET, POST, DELETE");
    }

    @Test
    public void requiresTheBearerTokenWhenOneIsSet() throws Exception {
        start(GatewayConfig.builder().token("s3cret"));
        assertError(call("GET", "/v1/health", null), 401, "unauthorized");
        assertError(call("GET", "/v1/health", null, "Authorization", "Bearer wrong"), 401, "unauthorized");
        assertThat(call("GET", "/v1/health", null, "Authorization", "Bearer s3cret").status).isEqualTo(200);
    }

    /**
     * Stands in for XMage's card database and deck types
     */
    private static final class FakeLibrary extends Library {

        String importedText;
        String validatedType;
        DeckCardLists validatedDeck;

        @Override
        public DeckImport importDeck(String text) {
            importedText = text;
            DeckCardLists deck = new DeckCardLists();
            deck.getCards().add(new DeckCardInfo("Forest", "277", "DMU", 98));
            return new DeckImport(deck, Collections.singletonList("Could not find card: 'Sol Rnig' at line 1"));
        }

        @Override
        public Set<String> getDeckTypes() {
            return new TreeSet<>(Arrays.asList("Constructed - Vintage", "Variant Magic - Commander"));
        }

        @Override
        public DeckCheck validateDeck(String deckType, DeckCardLists cards) {
            validatedType = deckType;
            validatedDeck = cards;
            return new DeckCheck(false, Collections.singletonList(
                    new DeckValidatorError(DeckValidatorErrorType.DECK_SIZE, "Deck", "Must contain 100 cards: has 98 cards", null)));
        }

        @Override
        public List<Printing> findCards(String name, int limit) {
            return Collections.singletonList(new Printing(name, "C21", "263"));
        }
    }

    @Test
    public void importsAndValidatesDecksWithXmagesLibrary() throws Exception {
        FakeLibrary fake = new FakeLibrary();
        library = fake;
        start(GatewayConfig.builder());
        assertThat(call("GET", "/v1/health", null).json().get("library").getAsBoolean()).isTrue();

        Response imported = call("POST", "/v1/library/decks/import", "{\"text\":\"1 Sol Rnig\\n98 Forest\"}");
        assertThat(imported.status).isEqualTo(200);
        assertThat(fake.importedText).isEqualTo("1 Sol Rnig\n98 Forest");
        JsonObject card = imported.json().getAsJsonObject("deck").getAsJsonArray("cards").get(0).getAsJsonObject();
        assertThat(card.get("cardName").getAsString()).isEqualTo("Forest");
        assertThat(card.get("amount").getAsInt()).isEqualTo(98);
        assertThat(imported.json().getAsJsonArray("errors").get(0).getAsString()).contains("Sol Rnig");

        Response validated = call("POST", "/v1/library/decks/validate", "{\"deckType\":\"Variant Magic - Commander\","
                + "\"deck\":" + imported.json().getAsJsonObject("deck") + "}");
        assertThat(validated.status).isEqualTo(200);
        assertThat(fake.validatedType).isEqualTo("Variant Magic - Commander");
        assertThat(fake.validatedDeck.getCards().get(0).getAmount()).isEqualTo(98);
        assertThat(validated.json().get("valid").getAsBoolean()).isFalse();
        JsonObject error = validated.json().getAsJsonArray("errors").get(0).getAsJsonObject();
        assertThat(error.get("errorType").getAsString()).isEqualTo("DECK_SIZE");
        assertThat(error.get("message").getAsString()).contains("100 cards");

        assertThat(call("GET", "/v1/library/deck-types", null).json().getAsJsonArray("deckTypes")).hasSize(2);
        Response cards = call("GET", "/v1/library/cards?name=Sol%20Ring", null);
        assertThat(cards.json().getAsJsonArray("cards").get(0).getAsJsonObject().get("name").getAsString()).isEqualTo("Sol Ring");

        assertError(call("GET", "/v1/library/cards", null), 400, "bad_request");
        assertError(call("POST", "/v1/library/decks/import", "{}"), 400, "bad_request");
        assertError(call("GET", "/v1/library/nothing", null), 404, "not_found");
    }

    @Test
    public void standaloneHasNoLibrary() throws Exception {
        start(GatewayConfig.builder());
        assertThat(call("GET", "/v1/health", null).json().get("library").getAsBoolean()).isFalse();
        assertError(call("POST", "/v1/library/decks/import", "{\"text\":\"1 Forest\"}"), 503, "library_unavailable");
        assertError(call("GET", "/v1/library/deck-types", null), 503, "library_unavailable");
    }
}
