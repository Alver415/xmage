package mage.gateway.http;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import mage.cards.decks.DeckCardLists;
import mage.gateway.GatewayConfig;
import mage.gateway.command.Arguments;
import mage.gateway.command.Command;
import mage.gateway.command.CommandRegistry;
import mage.gateway.library.Library;
import mage.gateway.session.EventLog;
import mage.gateway.session.EventsGoneException;
import mage.gateway.session.GatewaySession;
import mage.gateway.session.SessionRegistry;
import mage.players.net.UserData;
import org.apache.log4j.Logger;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The /v1 API:
 * <pre>
 * GET    /v1/health
 * GET    /v1/commands
 * POST   /v1/sessions                          {host?, port?, username, password?, userData?}
 * GET    /v1/sessions/{id}
 * DELETE /v1/sessions/{id}
 * POST   /v1/sessions/{id}/commands/{name}     the command's arguments
 * GET    /v1/sessions/{id}/events              server-sent events, resumable with Last-Event-ID
 * GET    /v1/sessions/{id}/events?after=&amp;wait= long poll
 * GET    /v1/library/deck-types
 * GET    /v1/library/cards?name=&amp;limit=
 * POST   /v1/library/decks/import              {text}
 * POST   /v1/library/decks/validate            {deckType, deck}
 * </pre>
 *
 * @author Alex Alvarez
 */
public final class ApiHandler implements HttpHandler {

    private static final Logger logger = Logger.getLogger(ApiHandler.class);

    private static final String ID = "([0-9a-fA-F-]{36})";
    private static final Pattern SESSION = Pattern.compile("^/v1/sessions/" + ID + "$");
    private static final Pattern COMMAND = Pattern.compile("^/v1/sessions/" + ID + "/commands/([A-Za-z]+)$");
    private static final Pattern EVENTS = Pattern.compile("^/v1/sessions/" + ID + "/events$");

    /**
     * Event streams per session; each holds one HTTP thread
     */
    static final int MAX_STREAMS_PER_SESSION = 4;
    static final long HEARTBEAT_MILLIS = 15000;
    static final int MAX_WAIT_SECONDS = 30;

    private final GatewayConfig config;
    private final SessionRegistry sessions;
    private final CommandRegistry commands;
    private final Gson gson;
    private final Library library;

    /**
     * @param library null where XMage's card database is not available (standalone)
     */
    public ApiHandler(GatewayConfig config, SessionRegistry sessions, CommandRegistry commands, Gson gson, Library library) {
        this.config = config;
        this.sessions = sessions;
        this.commands = commands;
        this.gson = gson;
        this.library = library;
    }

    @Override
    public void handle(HttpExchange httpExchange) {
        Exchange exchange = new Exchange(httpExchange, gson);
        try {
            route(exchange);
        } catch (Throwable failure) {
            ErrorMapper.Error error = ErrorMapper.map(failure);
            if (error.isUnexpected()) {
                logger.error("Gateway request " + exchange.method() + ' ' + exchange.path() + " failed", failure);
            }
            if (!exchange.responded()) {
                try {
                    exchange.json(error.getStatus(), error);
                } catch (IOException e) {
                    logger.debug("Gateway could not send an error response: " + e.getMessage());
                }
            }
        } finally {
            exchange.close();
        }
    }

    private void route(Exchange exchange) throws Exception {
        String path = exchange.path();
        String method = exchange.method();
        if ("/v1/health".equals(path)) {
            allow(method, "GET");
            health(exchange);
            return;
        }
        if ("/v1/commands".equals(path)) {
            allow(method, "GET");
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("commands", commands.names());
            exchange.json(200, body);
            return;
        }
        if ("/v1/sessions".equals(path)) {
            allow(method, "POST");
            openSession(exchange);
            return;
        }
        if (path.startsWith("/v1/library/")) {
            library(exchange, path, method);
            return;
        }
        Matcher matcher = SESSION.matcher(path);
        if (matcher.matches()) {
            if ("DELETE".equals(method)) {
                closeSession(exchange, matcher.group(1));
            } else {
                allow(method, "GET");
                describeSession(exchange, session(matcher.group(1)));
            }
            return;
        }
        matcher = COMMAND.matcher(path);
        if (matcher.matches()) {
            allow(method, "POST");
            command(exchange, session(matcher.group(1)), matcher.group(2));
            return;
        }
        matcher = EVENTS.matcher(path);
        if (matcher.matches()) {
            allow(method, "GET");
            GatewaySession session = session(matcher.group(1));
            if (exchange.query("after") != null) {
                poll(exchange, session);
            } else {
                stream(exchange, session);
            }
            return;
        }
        throw new GatewayException(404, "not_found", "No such resource: " + path);
    }

    private static void allow(String method, String allowed) {
        if (!allowed.equals(method)) {
            throw new GatewayException(405, "method_not_allowed", "Use " + allowed);
        }
    }

    private GatewaySession session(String id) {
        GatewaySession session = sessions.get(id);
        if (session == null) {
            throw new GatewayException(404, "unknown_session", "No session " + id + " (closed or expired)");
        }
        session.touch();
        return session;
    }

    private void health(Exchange exchange) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "ok");
        body.put("server", config.getServerHost() + ':' + config.getServerPort());
        body.put("sessions", sessions.all().size());
        body.put("library", library != null);
        exchange.json(200, body);
    }

    private void library(Exchange exchange, String path, String method) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        switch (path) {
            case "/v1/library/deck-types":
                allow(method, "GET");
                body.put("deckTypes", library().getDeckTypes());
                break;
            case "/v1/library/cards":
                allow(method, "GET");
                String name = exchange.query("name");
                if (name == null || name.trim().isEmpty()) {
                    throw new IllegalArgumentException("Missing query parameter 'name'");
                }
                int limit = exchange.query("limit") == null ? 20 : parseLimit(exchange.query("limit"));
                body.put("cards", library().findCards(name.trim(), limit));
                break;
            case "/v1/library/decks/import":
                allow(method, "POST");
                Arguments text = new Arguments(exchange.body(), gson);
                exchange.json(200, library().importDeck(text.string("text")));
                return;
            case "/v1/library/decks/validate":
                allow(method, "POST");
                Arguments deck = new Arguments(exchange.body(), gson);
                exchange.json(200, library().validateDeck(deck.string("deckType"), deck.object("deck", DeckCardLists.class)));
                return;
            default:
                throw new GatewayException(404, "not_found", "No such resource: " + path);
        }
        exchange.json(200, body);
    }

    private Library library() {
        if (library == null) {
            throw new GatewayException(503, "library_unavailable",
                    "Library operations need XMage's card database: start the gateway with its own server (--local)");
        }
        return library;
    }

    private static int parseLimit(String value) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'limit' must be a number");
        }
    }

    private void openSession(Exchange exchange) throws Exception {
        Arguments args = new Arguments(exchange.body(), gson);
        Integer port = args.has("port") ? args.integer("port") : null;
        SessionRegistry.ConnectRequest request = new SessionRegistry.ConnectRequest(
                args.optionalString("host"), port, args.string("username"), args.optionalString("password"),
                args.optionalObject("userData", UserData.class));
        GatewaySession session = sessions.open(request);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sessionId", session.getId());
        exchange.json(201, body);
    }

    private void describeSession(Exchange exchange, GatewaySession session) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sessionId", session.getId());
        body.put("connected", session.getSession().isConnected());
        body.put("userName", session.getSession().getUserName());
        body.put("lastEventId", session.getEvents().lastSeq());
        exchange.json(200, body);
    }

    private void closeSession(Exchange exchange, String id) throws IOException {
        if (!sessions.close(id)) {
            throw new GatewayException(404, "unknown_session", "No session " + id + " (closed or expired)");
        }
        exchange.empty(204);
    }

    private void command(Exchange exchange, GatewaySession session, String name) throws Exception {
        Command command = commands.get(name);
        if (command == null) {
            throw new GatewayException(404, "unknown_command", "No command " + name + "; GET /v1/commands lists them");
        }
        JsonObject body = exchange.body();
        GatewaySession.Result result = session.execute(command, new Arguments(body, gson));
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("result", result.getValue());
        response.put("messages", result.getMessages());
        exchange.json(200, response);
    }

    private void poll(Exchange exchange, GatewaySession session) throws Exception {
        long after = parseSeq(exchange.query("after"), "after");
        int wait = exchange.query("wait") == null ? 25 : Integer.parseInt(exchange.query("wait"));
        wait = Math.max(0, Math.min(MAX_WAIT_SECONDS, wait));
        List<EventLog.Event> events = session.getEvents().await(after, wait * 1000L);
        StringBuilder json = new StringBuilder("{\"events\":[");
        long last = after;
        for (int i = 0; i < events.size(); i++) {
            EventLog.Event event = events.get(i);
            if (i > 0) {
                json.append(',');
            }
            json.append("{\"id\":").append(event.getSeq())
                    .append(",\"event\":").append(gson.toJson(event.getName()))
                    .append(",\"data\":").append(event.getData()).append('}');
            last = event.getSeq();
        }
        json.append("],\"lastEventId\":").append(last).append('}');
        exchange.sendJson(200, json.toString());
    }

    private void stream(Exchange exchange, GatewaySession session) throws Exception {
        EventLog log = session.getEvents();
        String resume = exchange.header("Last-Event-ID");
        if (resume == null) {
            resume = exchange.query("lastEventId");
        }
        long last;
        if (resume != null) {
            last = parseSeq(resume, "Last-Event-ID");
            // throws EventsGoneException (410) before the stream starts
            log.after(last);
        } else {
            // a new reader gets everything still kept
            last = log.oldestKept() - 1;
        }
        if (session.getOpenStreams() >= MAX_STREAMS_PER_SESSION) {
            throw new GatewayException(429, "too_many_streams", "A session may have " + MAX_STREAMS_PER_SESSION + " event streams");
        }
        session.streamOpened();
        try (OutputStream out = exchange.eventStream()) {
            out.write(": stream open\n\n".getBytes(StandardCharsets.UTF_8));
            out.flush();
            while (!session.isClosed()) {
                List<EventLog.Event> events;
                try {
                    events = log.await(last, HEARTBEAT_MILLIS);
                } catch (EventsGoneException e) {
                    // fell behind: end the stream; the reader resumes and gets 410
                    break;
                }
                if (events.isEmpty()) {
                    if (log.isClosed()) {
                        break;
                    }
                    out.write(": keep-alive\n\n".getBytes(StandardCharsets.UTF_8));
                } else {
                    StringBuilder text = new StringBuilder();
                    for (EventLog.Event event : events) {
                        text.append("id: ").append(event.getSeq()).append('\n')
                                .append("event: ").append(event.getName()).append('\n')
                                .append("data: ").append(event.getData()).append("\n\n");
                        last = event.getSeq();
                    }
                    out.write(text.toString().getBytes(StandardCharsets.UTF_8));
                }
                out.flush();
            }
        } catch (IOException e) {
            // the reader went away
            logger.debug("Gateway event stream of session " + session.getId() + " ended: " + e.getMessage());
        } finally {
            session.streamClosed();
        }
    }

    private static long parseSeq(String value, String name) {
        try {
            long seq = Long.parseLong(value.trim());
            if (seq < 0) {
                throw new NumberFormatException();
            }
            return seq;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + name + "' must be an event id (0 or more)");
        }
    }
}
