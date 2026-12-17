package mage.gateway.local;

import mage.server.util.ConfigFactory;
import mage.server.util.ConfigWrapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Paths;

/**
 * An XMage server started in the gateway's own JVM (standalone.Main --local), so the gateway can offer library
 * operations from the server's card database and deck types. The server is started exactly as its own start scripts
 * start it: from its folder (the working directory, holding config, plugins and db) with its lib folder on the class
 * path, and with its usual system properties (xmage.config.path, xmage.testMode, xmage.adminPassword, ...).
 *
 * @author Alex Alvarez
 */
public final class LocalServer {

    private static final String CONFIG_PATH_PROPERTY = "xmage.config.path";
    private static final int CONNECT_TIMEOUT_MILLIS = 2000;

    private LocalServer() {
    }

    /**
     * Starts the server in this JVM and returns where the gateway reaches it. Fails when another server already
     * answers at its address or when it does not start (its log says why).
     */
    public static InetSocketAddress start() {
        String configPath = System.getProperty(CONFIG_PATH_PROPERTY, Paths.get("config", "config.xml").toString());
        ConfigWrapper config = new ConfigWrapper(ConfigFactory.loadFromFile(configPath));
        String host = reachableHost(config.getServerAddress());
        int port = config.getPort();
        if (answers(host, port)) {
            throw new IllegalStateException("An XMage server already answers at " + host + ':' + port
                    + "; stop it, or put the gateway in front of it with --server " + host + ':' + port);
        }
        mage.server.Main.main(new String[0]);
        if (!answers(host, port)) {
            throw new IllegalStateException("The XMage server did not start at " + host + ':' + port
                    + "; see mageserver.log");
        }
        return InetSocketAddress.createUnresolved(host, port);
    }

    /**
     * Where to reach a server bound to [serverAddress]: a wildcard bind address over loopback
     */
    static String reachableHost(String serverAddress) {
        if (serverAddress == null || serverAddress.isEmpty() || "0.0.0.0".equals(serverAddress)
                || "::".equals(serverAddress) || "[::]".equals(serverAddress)) {
            return "localhost";
        }
        return serverAddress;
    }

    private static boolean answers(String host, int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MILLIS);
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
