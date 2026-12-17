package mage.gateway;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Gateway settings, validated on build. The gateway binds to loopback by default; binding to any other address
 * requires a bearer token.
 *
 * @author Alex Alvarez
 */
public final class GatewayConfig {

    public static final String DEFAULT_BIND_ADDRESS = "127.0.0.1";
    public static final int DEFAULT_PORT = 17180;
    public static final int DEFAULT_EVENT_LOG_SIZE = 2000;
    public static final int DEFAULT_IDLE_TIMEOUT_SECONDS = 300;
    public static final int DEFAULT_MAX_SESSIONS = 32;

    private final String bindAddress;
    private final int port;
    private final String token;
    private final List<String> allowedOrigins;
    private final String serverHost;
    private final int serverPort;
    private final boolean forceRemote;
    private final int eventLogSize;
    private final int idleTimeoutSeconds;
    private final int maxSessions;
    private final boolean loopbackOnly;

    private GatewayConfig(Builder builder) {
        this.bindAddress = builder.bindAddress;
        this.port = builder.port;
        this.token = builder.token == null ? "" : builder.token;
        this.allowedOrigins = Collections.unmodifiableList(new ArrayList<>(builder.allowedOrigins));
        this.serverHost = builder.serverHost;
        this.serverPort = builder.serverPort;
        this.forceRemote = builder.forceRemote;
        this.eventLogSize = builder.eventLogSize;
        this.idleTimeoutSeconds = builder.idleTimeoutSeconds;
        this.maxSessions = builder.maxSessions;
        this.loopbackOnly = isLoopback(bindAddress);

        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("Gateway port must be 0-65535: " + port);
        }
        if (serverHost == null || serverHost.isEmpty() || serverPort <= 0 || serverPort > 65535) {
            throw new IllegalArgumentException("Gateway needs the XMage server's host and port");
        }
        if (!loopbackOnly && this.token.isEmpty()) {
            throw new IllegalArgumentException("Gateway bound to " + bindAddress + " needs a token");
        }
        if (eventLogSize < 1 || idleTimeoutSeconds < 1 || maxSessions < 1) {
            throw new IllegalArgumentException("Gateway event log size, idle timeout and session limit must be positive");
        }
    }

    private static boolean isLoopback(String address) {
        try {
            return InetAddress.getByName(address).isLoopbackAddress();
        } catch (UnknownHostException e) {
            throw new IllegalArgumentException("Unknown gateway bind address: " + address, e);
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public String getBindAddress() {
        return bindAddress;
    }

    public int getPort() {
        return port;
    }

    /**
     * Bearer token clients must send, or empty for none (loopback only)
     */
    public String getToken() {
        return token;
    }

    /**
     * Browser origins allowed to call the gateway (CORS); empty means requests carrying an Origin are refused
     */
    public List<String> getAllowedOrigins() {
        return allowedOrigins;
    }

    /**
     * XMage server used when a session does not name one
     */
    public String getServerHost() {
        return serverHost;
    }

    public int getServerPort() {
        return serverPort;
    }

    /**
     * Whether connections must stay remote even when the server runs in the gateway's JVM (--local)
     */
    public boolean isForceRemote() {
        return forceRemote;
    }

    /**
     * How many recent events each session keeps for resuming streams
     */
    public int getEventLogSize() {
        return eventLogSize;
    }

    /**
     * Seconds without requests or open streams before a session is disconnected
     */
    public int getIdleTimeoutSeconds() {
        return idleTimeoutSeconds;
    }

    public int getMaxSessions() {
        return maxSessions;
    }

    public boolean isLoopbackOnly() {
        return loopbackOnly;
    }

    @Override
    public String toString() {
        return "address=" + bindAddress + ", port=" + port + ", token=" + (token.isEmpty() ? "none" : "set")
                + ", origins=" + allowedOrigins + ", server=" + serverHost + ':' + serverPort;
    }

    public static final class Builder {

        private String bindAddress = DEFAULT_BIND_ADDRESS;
        private int port = DEFAULT_PORT;
        private String token = "";
        private final List<String> allowedOrigins = new ArrayList<>();
        private String serverHost = "localhost";
        private int serverPort = 17171;
        private boolean forceRemote = false;
        private int eventLogSize = DEFAULT_EVENT_LOG_SIZE;
        private int idleTimeoutSeconds = DEFAULT_IDLE_TIMEOUT_SECONDS;
        private int maxSessions = DEFAULT_MAX_SESSIONS;

        private Builder() {
        }

        public Builder bindAddress(String bindAddress) {
            this.bindAddress = bindAddress;
            return this;
        }

        public Builder port(int port) {
            this.port = port;
            return this;
        }

        public Builder token(String token) {
            this.token = token;
            return this;
        }

        public Builder allowedOrigin(String origin) {
            this.allowedOrigins.add(origin);
            return this;
        }

        public Builder server(String host, int port) {
            this.serverHost = host;
            this.serverPort = port;
            return this;
        }

        public Builder forceRemote(boolean forceRemote) {
            this.forceRemote = forceRemote;
            return this;
        }

        public Builder eventLogSize(int eventLogSize) {
            this.eventLogSize = eventLogSize;
            return this;
        }

        public Builder idleTimeoutSeconds(int idleTimeoutSeconds) {
            this.idleTimeoutSeconds = idleTimeoutSeconds;
            return this;
        }

        public Builder maxSessions(int maxSessions) {
            this.maxSessions = maxSessions;
            return this;
        }

        public GatewayConfig build() {
            return new GatewayConfig(this);
        }
    }
}
