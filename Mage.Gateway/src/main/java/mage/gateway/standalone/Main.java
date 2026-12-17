package mage.gateway.standalone;

import mage.gateway.GatewayConfig;
import mage.gateway.GatewayServer;
import mage.gateway.library.Library;
import mage.gateway.local.LocalServer;
import org.apache.log4j.BasicConfigurator;
import org.apache.log4j.Logger;

import java.net.InetSocketAddress;

/**
 * Runs the gateway, either in front of an XMage server that is already running or with one of its own:
 * <pre>
 * java -jar mage-gateway.jar --server host:port [--bind address] [--port port] [--origin url]...
 * java -cp "lib/*:../mage-gateway/lib/*" mage.gateway.standalone.Main --local [--bind address] [--port port] ...
 * </pre>
 * With --local the server is started in this JVM (see LocalServer): run it from the server's folder with the server's
 * lib folder first on the class path. Only then does the gateway offer library operations (deck import, deck
 * validation, card lookup), which need the server's card database and deck types.
 * <p>
 * Binding beyond loopback needs a token, read from the XMAGE_GATEWAY_TOKEN environment variable so it stays out of
 * process listings.
 *
 * @author Alex Alvarez
 */
public final class Main {

    private static final String TOKEN_VARIABLE = "XMAGE_GATEWAY_TOKEN";

    private Main() {
    }

    /**
     * What the command line asks for: the gateway's settings, and whether to start a server for it
     */
    static final class Options {

        final GatewayConfig.Builder gateway;
        final boolean local;

        Options(GatewayConfig.Builder gateway, boolean local) {
            this.gateway = gateway;
            this.local = local;
        }
    }

    public static void main(String[] args) throws Exception {
        Options options;
        try {
            options = parse(args, System.getenv(TOKEN_VARIABLE));
            options.gateway.build(); // report bad settings before anything starts
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.err.println(usage());
            System.exit(2);
            return;
        }
        // a log4j.properties on the class path (the server's, with --local) or -Dlog4j.configuration wins; otherwise
        // log to the console
        if (!Logger.getRootLogger().getAllAppenders().hasMoreElements()) {
            BasicConfigurator.configure();
        }
        Logger logger = Logger.getLogger(Main.class);
        GatewayServer gateway;
        if (options.local) {
            InetSocketAddress server;
            try {
                server = LocalServer.start();
            } catch (RuntimeException e) {
                logger.fatal("Gateway not started - " + e.getMessage(), e);
                System.exit(1);
                return;
            }
            // in one JVM, JBoss Remoting would otherwise hand the server's objects to the gateway by reference
            GatewayConfig config = options.gateway.server(server.getHostString(), server.getPort()).forceRemote(true).build();
            gateway = GatewayServer.start(config, new Library());
        } else {
            gateway = GatewayServer.start(options.gateway.build());
        }
        Runtime.getRuntime().addShutdownHook(new Thread(gateway::close, "XMAGE gateway shutdown"));
        logger.info("Gateway ready for XMage server " + gateway.getConfig().getServerHost() + ':'
                + gateway.getConfig().getServerPort() + (options.local ? " (local, with library)" : ""));
    }

    static Options parse(String[] args, String token) {
        GatewayConfig.Builder builder = GatewayConfig.builder().token(token);
        boolean local = false;
        boolean server = false;
        for (int i = 0; i < args.length; i++) {
            String option = args[i];
            if ("--help".equals(option)) {
                throw new IllegalArgumentException("Mage.Gateway");
            }
            if ("--local".equals(option)) {
                local = true;
                continue;
            }
            if (i + 1 >= args.length) {
                throw new IllegalArgumentException("Missing value for " + option);
            }
            String value = args[++i];
            switch (option) {
                case "--server":
                    int colon = value.lastIndexOf(':');
                    if (colon <= 0) {
                        throw new IllegalArgumentException("--server needs host:port");
                    }
                    builder.server(value.substring(0, colon), port(value.substring(colon + 1)));
                    server = true;
                    break;
                case "--bind":
                    builder.bindAddress(value);
                    break;
                case "--port":
                    builder.port(port(value));
                    break;
                case "--origin":
                    builder.allowedOrigin(value);
                    break;
                default:
                    throw new IllegalArgumentException("Unknown option " + option);
            }
        }
        if (local && server) {
            throw new IllegalArgumentException("--local starts its own server: leave out --server");
        }
        return new Options(builder, local);
    }

    private static int port(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Not a port: " + value);
        }
    }

    private static String usage() {
        return "Usage: java -jar mage-gateway.jar --server host:port [--bind address] [--port port] [--origin url]...\n"
                + "   or, from the server's folder with its lib first on the class path:\n"
                + "       mage.gateway.standalone.Main --local [--bind address] [--port port] [--origin url]...\n"
                + "Set " + TOKEN_VARIABLE + " to require a bearer token (needed when --bind is not loopback).";
    }
}
