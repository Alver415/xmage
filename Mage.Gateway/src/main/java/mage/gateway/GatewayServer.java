package mage.gateway;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpServer;
import mage.gateway.command.CommandRegistry;
import mage.gateway.http.AccessFilter;
import mage.gateway.http.ApiHandler;
import mage.gateway.json.GatewayJson;
import mage.gateway.library.Library;
import mage.gateway.session.SessionRegistry;
import mage.interfaces.MageClient;
import mage.remote.Session;
import mage.remote.SessionImpl;
import mage.util.XmageThreadFactory;
import org.apache.log4j.Logger;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Mage.Gateway: XMage's client protocol over HTTP and server-sent events, for clients that can't use XMage's Java
 * client. Each gateway session is an ordinary XMage client session (SessionImpl), so the server's own checks apply
 * and the gateway adds no game logic. Runs in front of a running server, or with a server of its own in the same JVM (see standalone.Main).
 *
 * @author Alex Alvarez
 */
public final class GatewayServer implements AutoCloseable {

    private static final Logger logger = Logger.getLogger(GatewayServer.class);

    private static final String THREAD_PREFIX_HTTP = "XMAGE gateway http";
    /**
     * Concurrent requests, open event streams included
     */
    private static final int MAX_THREADS = 64;
    private static final int MAX_QUEUED = 64;

    private final GatewayConfig config;
    private final SessionRegistry sessions;
    private final HttpServer server;
    private final ThreadPoolExecutor executor;

    private GatewayServer(GatewayConfig config, Function<MageClient, Session> sessionFactory, Library library) throws IOException {
        this.config = config;
        Gson gson = GatewayJson.create();
        this.sessions = new SessionRegistry(config, gson, sessionFactory);
        this.server = HttpServer.create(new InetSocketAddress(InetAddress.getByName(config.getBindAddress()), config.getPort()), 0);
        this.executor = new ThreadPoolExecutor(MAX_THREADS, MAX_THREADS, 60, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(MAX_QUEUED), new XmageThreadFactory(THREAD_PREFIX_HTTP));
        this.executor.allowCoreThreadTimeOut(true);
        HttpContext api = server.createContext("/v1/", new ApiHandler(config, sessions, CommandRegistry.standard(), gson, library));
        api.getFilters().add(new AccessFilter(config));
        server.setExecutor(executor);
    }

    /**
     * Starts the gateway without library operations (standalone: no card database)
     */
    public static GatewayServer start(GatewayConfig config) throws IOException {
        return start(config, SessionImpl::new, null);
    }

    /**
     * Starts the gateway with library operations, in a JVM holding a server, with its card database and deck types (standalone.Main --local)
     */
    public static GatewayServer start(GatewayConfig config, Library library) throws IOException {
        return start(config, SessionImpl::new, library);
    }

    static GatewayServer start(GatewayConfig config, Function<MageClient, Session> sessionFactory, Library library) throws IOException {
        GatewayServer gateway = new GatewayServer(config, sessionFactory, library);
        gateway.server.start();
        logger.info("Gateway started on " + gateway.getAddress() + " (" + config + ')');
        return gateway;
    }

    /**
     * The bound address, with the real port when the configured port was 0
     */
    public InetSocketAddress getAddress() {
        return server.getAddress();
    }

    public GatewayConfig getConfig() {
        return config;
    }

    /**
     * Disconnects every session from XMage, ends their event streams and stops listening
     */
    @Override
    public void close() {
        sessions.close();
        server.stop(1);
        executor.shutdownNow();
        logger.info("Gateway stopped");
    }
}
