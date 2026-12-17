package mage.gateway.session;

import com.google.gson.Gson;
import mage.gateway.GatewayConfig;
import mage.interfaces.MageClient;
import mage.players.net.UserData;
import mage.remote.Connection;
import mage.remote.Session;
import mage.remote.SessionImpl;
import mage.util.XmageThreadFactory;
import org.apache.log4j.Logger;

import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * The gateway's sessions. Keeps each connected one alive with XMage's ping, as XMage's client does, and disconnects
 * sessions that have had no requests and no open event stream for the configured idle time.
 *
 * @author Alex Alvarez
 */
public final class SessionRegistry implements AutoCloseable {

    private static final Logger logger = Logger.getLogger(SessionRegistry.class);

    /**
     * Same interval as XMage's client (TablesPanel.PING_SERVER_SECS)
     */
    private static final int PING_SECONDS = 20;
    private static final String THREAD_PREFIX_UPKEEP = "XMAGE gateway upkeep";

    /**
     * Who connects, and where; host and port null mean the configured server
     */
    public static final class ConnectRequest {

        private final String host;
        private final Integer port;
        private final String username;
        private final String password;
        private final UserData userData;

        public ConnectRequest(String host, Integer port, String username, String password, UserData userData) {
            this.host = host;
            this.port = port;
            this.username = username;
            this.password = password;
            this.userData = userData;
        }
    }

    /**
     * The XMage server refused or could not be reached
     */
    public static final class ConnectFailedException extends Exception {

        public ConnectFailedException(String message) {
            super(message);
        }
    }

    /**
     * The gateway is at its session limit
     */
    public static final class TooManySessionsException extends Exception {

        public TooManySessionsException(int limit) {
            super("The gateway already has " + limit + " sessions");
        }
    }

    private final GatewayConfig config;
    private final Gson gson;
    private final Function<MageClient, Session> sessionFactory;
    private final ConcurrentMap<String, GatewaySession> sessions = new ConcurrentHashMap<>();
    private final ScheduledExecutorService upkeep;

    public SessionRegistry(GatewayConfig config, Gson gson) {
        this(config, gson, SessionImpl::new);
    }

    public SessionRegistry(GatewayConfig config, Gson gson, Function<MageClient, Session> sessionFactory) {
        this.config = config;
        this.gson = gson;
        this.sessionFactory = sessionFactory;
        this.upkeep = Executors.newSingleThreadScheduledExecutor(new XmageThreadFactory(THREAD_PREFIX_UPKEEP));
        this.upkeep.scheduleWithFixedDelay(this::upkeep, PING_SECONDS, PING_SECONDS, TimeUnit.SECONDS);
    }

    /**
     * Connects a new session to XMage; blocks while XMage logs it in
     */
    public GatewaySession open(ConnectRequest request) throws ConnectFailedException, TooManySessionsException {
        if (request.username == null || request.username.trim().isEmpty()) {
            throw new IllegalArgumentException("Missing argument 'username'");
        }
        if (sessions.size() >= config.getMaxSessions()) {
            throw new TooManySessionsException(config.getMaxSessions());
        }
        Connection connection = config.isForceRemote() ? new Connection("&force_remote=true") : new Connection();
        connection.setHost(request.host != null ? request.host : config.getServerHost());
        connection.setPort(request.port != null ? request.port : config.getServerPort());
        connection.setUsername(request.username);
        connection.setPassword(request.password == null ? "" : request.password);
        connection.setProxyType(Connection.ProxyType.NONE);
        connection.setUserData(request.userData != null ? request.userData : UserData.getDefaultUserDataView());

        String id = UUID.randomUUID().toString();
        GatewaySession session = new GatewaySession(id, gson, new EventLog(config.getEventLogSize()), sessionFactory);
        GatewaySession.Result result = session.connect(connection);
        if (!Boolean.TRUE.equals(result.getValue())) {
            session.close();
            String reason = result.getMessages().isEmpty()
                    ? session.getSession().getLastError()
                    : String.join(" ", result.getMessages());
            throw new ConnectFailedException("XMage refused the connection"
                    + (reason == null || reason.isEmpty() ? "" : ": " + reason));
        }
        sessions.put(id, session);
        logger.info("Gateway session " + id + " connected as " + request.username + " to "
                + connection.getHost() + ':' + connection.getPort());
        return session;
    }

    /**
     * @return the session, or null if there is none (it may have expired)
     */
    public GatewaySession get(String id) {
        return sessions.get(id);
    }

    public Collection<GatewaySession> all() {
        return sessions.values();
    }

    public boolean close(String id) {
        GatewaySession session = sessions.remove(id);
        if (session == null) {
            return false;
        }
        session.close();
        logger.info("Gateway session " + id + " closed");
        return true;
    }

    /**
     * Pings XMage for each session in use and closes idle ones; runs every PING_SECONDS
     */
    void upkeep() {
        long idleLimit = TimeUnit.SECONDS.toMillis(config.getIdleTimeoutSeconds());
        long now = System.currentTimeMillis();
        for (GatewaySession session : sessions.values()) {
            try {
                if (session.getOpenStreams() == 0 && now - session.getLastActivity() > idleLimit) {
                    logger.info("Gateway session " + session.getId() + " expired after " + config.getIdleTimeoutSeconds() + " idle seconds");
                    close(session.getId());
                } else {
                    session.ping();
                }
            } catch (RuntimeException e) {
                logger.warn("Gateway session " + session.getId() + " upkeep failed: " + e.getMessage());
            }
        }
    }

    @Override
    public void close() {
        upkeep.shutdownNow();
        for (String id : sessions.keySet()) {
            close(id);
        }
    }
}
