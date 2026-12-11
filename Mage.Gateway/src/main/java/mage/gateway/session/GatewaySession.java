package mage.gateway.session;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import mage.gateway.command.Arguments;
import mage.gateway.command.Command;
import mage.interfaces.MageClient;
import mage.interfaces.callback.ClientCallback;
import mage.remote.Connection;
import mage.remote.Session;
import mage.utils.MageVersion;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * One XMage user connected through the gateway: XMage's own client {@link Session} plus the log of what the server
 * sent it. Callbacks arrive on JBoss Remoting threads; they are turned into JSON once, on arrival, and only appended
 * to the log, so no lock is held across network I/O.
 * <p>
 * XMage's client reports failures through {@link #showMessage} and {@link #showError} on the calling thread. During a
 * command those messages are returned with its result; at other times they become gateway events.
 *
 * @author Alex Alvarez
 */
public class GatewaySession implements MageClient {

    private static final Logger logger = Logger.getLogger(GatewaySession.class);
    private static final MageVersion VERSION = new MageVersion(MageClient.class);

    /**
     * Event names for what the client side itself reports; every other event is named after its ClientCallbackMethod
     */
    public static final String EVENT_CONNECTED = "gateway.connected";
    public static final String EVENT_DISCONNECTED = "gateway.disconnected";
    public static final String EVENT_MESSAGE = "gateway.message";
    public static final String EVENT_ERROR = "gateway.error";

    /**
     * A command's result and the messages XMage's client reported while running it
     */
    public static final class Result {

        private final Object value;
        private final List<String> messages;

        Result(Object value, List<String> messages) {
            this.value = value;
            this.messages = Collections.unmodifiableList(messages);
        }

        public Object getValue() {
            return value;
        }

        public List<String> getMessages() {
            return messages;
        }
    }

    private final String id;
    private final Gson gson;
    private final EventLog events;
    private final Session session;
    private final ThreadLocal<List<String>> captured = new ThreadLocal<>();
    private final AtomicInteger openStreams = new AtomicInteger();
    private volatile long lastActivity = System.currentTimeMillis();
    private volatile boolean closed;

    public GatewaySession(String id, Gson gson, EventLog events, Function<MageClient, Session> sessionFactory) {
        this.id = id;
        this.gson = gson;
        this.events = events;
        this.session = sessionFactory.apply(this);
    }

    public String getId() {
        return id;
    }

    public EventLog getEvents() {
        return events;
    }

    public Session getSession() {
        return session;
    }

    /**
     * Connects to the XMage server; the result's value is whether the server accepted the login
     */
    public Result connect(Connection connection) {
        return capture(() -> session.connectStart(connection));
    }

    public Result execute(Command command, Arguments arguments) throws Exception {
        touch();
        return capture(() -> command.execute(session, arguments));
    }

    private interface Call {
        Object run() throws Exception;
    }

    private Result capture(Call call) throws RuntimeException {
        List<String> messages = new ArrayList<>();
        captured.set(messages);
        try {
            return new Result(call.run(), messages);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new CommandFailedException(e, messages);
        } finally {
            captured.remove();
        }
    }

    /**
     * A command threw a checked XMage exception; carries the messages reported before it
     */
    public static final class CommandFailedException extends RuntimeException {

        private final List<String> messages;

        CommandFailedException(Exception cause, List<String> messages) {
            super(cause.getMessage(), cause);
            this.messages = Collections.unmodifiableList(new ArrayList<>(messages));
        }

        public List<String> getMessages() {
            return messages;
        }
    }

    public void touch() {
        lastActivity = System.currentTimeMillis();
    }

    public long getLastActivity() {
        return lastActivity;
    }

    public void streamOpened() {
        openStreams.incrementAndGet();
        touch();
    }

    public void streamClosed() {
        openStreams.decrementAndGet();
        touch();
    }

    public int getOpenStreams() {
        return openStreams.get();
    }

    public boolean isClosed() {
        return closed;
    }

    public void ping() {
        if (!closed && session.isConnected()) {
            session.ping();
        }
    }

    /**
     * Disconnects from XMage (ending the user's server session) and ends the event log
     */
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        try {
            session.connectStop(false, false);
        } catch (RuntimeException e) {
            logger.warn("Gateway session " + id + " did not disconnect cleanly: " + e.getMessage());
        } finally {
            events.close();
        }
    }

    private void notice(String name, String key, Object value) {
        JsonObject data = new JsonObject();
        data.add(key, gson.toJsonTree(value));
        events.append(name, gson.toJson(data));
    }

    @Override
    public MageVersion getVersion() {
        return VERSION;
    }

    @Override
    public void connected(String message) {
        notice(EVENT_CONNECTED, "message", message);
    }

    @Override
    public void disconnected(boolean askToReconnect, boolean keepMySessionActive) {
        notice(EVENT_DISCONNECTED, "askToReconnect", askToReconnect);
    }

    @Override
    public void showMessage(String message) {
        List<String> messages = captured.get();
        if (messages != null) {
            messages.add(message);
        } else {
            notice(EVENT_MESSAGE, "message", message);
        }
    }

    @Override
    public void showError(String message) {
        List<String> messages = captured.get();
        if (messages != null) {
            messages.add(message);
        } else {
            notice(EVENT_ERROR, "message", message);
        }
    }

    @Override
    public void onNewConnection() {
        // nothing to prepare: events are delivered as they come
    }

    @Override
    public void onCallback(ClientCallback callback) {
        try {
            // as XMage's own client does before reading the data
            callback.decompressData();
            Map<String, Object> event = new LinkedHashMap<>();
            event.put("method", callback.getMethod());
            event.put("messageId", callback.getMessageId());
            event.put("objectId", callback.getObjectId());
            event.put("data", callback.getData());
            events.append(callback.getMethod().name(), gson.toJson(event));
        } catch (RuntimeException e) {
            logger.error("Gateway session " + id + " could not convert " + callback.getInfo(), e);
            notice(EVENT_ERROR, "message", "Could not convert " + callback.getInfo() + ": " + e.getMessage());
        }
    }
}
