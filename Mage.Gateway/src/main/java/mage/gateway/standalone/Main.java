package mage.gateway.standalone;

import mage.gateway.GatewayConfig;
import mage.gateway.GatewayServer;
import org.apache.log4j.BasicConfigurator;
import org.apache.log4j.Logger;

/**
 * Runs the gateway on its own, in front of any XMage server:
 * <pre>
 * java -jar mage-gateway.jar --server host:port [--bind address] [--port port] [--origin url]...
 * </pre>
 * Binding beyond loopback needs a token, read from the XMAGE_GATEWAY_TOKEN environment variable so it stays out of
 * process listings.
 *
 * @author Alex Alvarez
 */
public final class Main {

    private static final Logger logger = Logger.getLogger(Main.class);
    private static final String TOKEN_VARIABLE = "XMAGE_GATEWAY_TOKEN";

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        // a log4j.properties on the class path (or -Dlog4j.configuration) wins; otherwise log to the console
        if (!Logger.getRootLogger().getAllAppenders().hasMoreElements()) {
            BasicConfigurator.configure();
        }
        GatewayConfig config;
        try {
            config = parse(args, System.getenv(TOKEN_VARIABLE));
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.err.println(usage());
            System.exit(2);
            return;
        }
        GatewayServer gateway = GatewayServer.start(config);
        Runtime.getRuntime().addShutdownHook(new Thread(gateway::close, "XMAGE gateway shutdown"));
        logger.info("Gateway ready for XMage server " + config.getServerHost() + ':' + config.getServerPort());
    }

    static GatewayConfig parse(String[] args, String token) {
        GatewayConfig.Builder builder = GatewayConfig.builder().token(token);
        for (int i = 0; i < args.length; i++) {
            String option = args[i];
            if ("--help".equals(option)) {
                throw new IllegalArgumentException("Mage.Gateway");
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
        return builder.build();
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
                + "Set " + TOKEN_VARIABLE + " to require a bearer token (needed when --bind is not loopback).";
    }
}
