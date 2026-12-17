package mage.gateway.http;

import com.sun.net.httpserver.Filter;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import mage.gateway.GatewayConfig;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Who may call the gateway:
 * <ul>
 * <li>bound to loopback, only requests addressed to a loopback name (a web page can't reach it through DNS rebinding);</li>
 * <li>a request from a browser page (with an Origin header) only from a configured origin (CORS);</li>
 * <li>with a token configured (required beyond loopback), only requests carrying it as a bearer token.</li>
 * </ul>
 *
 * @author Alex Alvarez
 */
public final class AccessFilter extends Filter {

    private static final Set<String> LOOPBACK_HOSTS = new HashSet<>(Arrays.asList("localhost", "127.0.0.1", "[::1]", "::1"));

    private final GatewayConfig config;

    public AccessFilter(GatewayConfig config) {
        this.config = config;
    }

    @Override
    public String description() {
        return "Gateway access: loopback host check, CORS origins, bearer token";
    }

    @Override
    public void doFilter(HttpExchange exchange, Chain chain) throws IOException {
        Headers request = exchange.getRequestHeaders();
        if (config.isLoopbackOnly() && !isLoopbackHost(request.getFirst("Host"))) {
            refuse(exchange, 403, "forbidden_host", "Requests must address the gateway by a loopback name");
            return;
        }
        String origin = request.getFirst("Origin");
        if (origin != null) {
            if (!config.getAllowedOrigins().contains(origin)) {
                refuse(exchange, 403, "forbidden_origin", "Origin not allowed: " + origin);
                return;
            }
            Headers response = exchange.getResponseHeaders();
            response.set("Access-Control-Allow-Origin", origin);
            response.set("Vary", "Origin");
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                response.set("Access-Control-Allow-Methods", "GET, POST, DELETE");
                response.set("Access-Control-Allow-Headers", "Authorization, Content-Type, Last-Event-ID");
                response.set("Access-Control-Max-Age", "600");
                exchange.sendResponseHeaders(204, -1);
                exchange.close();
                return;
            }
        }
        if (!config.getToken().isEmpty() && !hasToken(request.getFirst("Authorization"))) {
            exchange.getResponseHeaders().set("WWW-Authenticate", "Bearer");
            refuse(exchange, 401, "unauthorized", "A bearer token is required");
            return;
        }
        chain.doFilter(exchange);
    }

    static boolean isLoopbackHost(String host) {
        if (host == null) {
            return false;
        }
        String name = host.trim().toLowerCase(Locale.ROOT);
        if (name.startsWith("[")) {
            int end = name.indexOf(']');
            name = end < 0 ? name : name.substring(0, end + 1);
        } else {
            int colon = name.lastIndexOf(':');
            if (colon >= 0 && name.indexOf(':') == colon) {
                name = name.substring(0, colon);
            }
        }
        return LOOPBACK_HOSTS.contains(name);
    }

    private boolean hasToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return false;
        }
        byte[] given = authorization.substring("Bearer ".length()).trim().getBytes(StandardCharsets.UTF_8);
        byte[] expected = config.getToken().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(given, expected);
    }

    private static void refuse(HttpExchange exchange, int status, String code, String message) throws IOException {
        byte[] body = ("{\"code\":\"" + code + "\",\"message\":\"" + message.replace("\\", "\\\\").replace("\"", "\\\"") + "\",\"messages\":[]}")
                .getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
        exchange.close();
    }
}
