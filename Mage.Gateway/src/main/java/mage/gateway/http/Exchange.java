package mage.gateway.http;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * One HTTP request and its response: bounded JSON bodies in, JSON or an event stream out
 *
 * @author Alex Alvarez
 */
final class Exchange {

    /**
     * Largest request body; a 250-card deck is about 20 KB of JSON
     */
    static final int MAX_BODY_BYTES = 1024 * 1024;

    private final HttpExchange exchange;
    private final Gson gson;
    private Map<String, String> query;
    private boolean responded;

    Exchange(HttpExchange exchange, Gson gson) {
        this.exchange = exchange;
        this.gson = gson;
    }

    String method() {
        return exchange.getRequestMethod();
    }

    String path() {
        return exchange.getRequestURI().getPath();
    }

    String header(String name) {
        return exchange.getRequestHeaders().getFirst(name);
    }

    String query(String name) {
        if (query == null) {
            query = new HashMap<>();
            String raw = exchange.getRequestURI().getRawQuery();
            if (raw != null) {
                for (String pair : raw.split("&")) {
                    int equals = pair.indexOf('=');
                    String key = equals < 0 ? pair : pair.substring(0, equals);
                    String value = equals < 0 ? "" : pair.substring(equals + 1);
                    try {
                        query.put(URLDecoder.decode(key, "UTF-8"), URLDecoder.decode(value, "UTF-8"));
                    } catch (IOException | IllegalArgumentException e) {
                        throw new IllegalArgumentException("Malformed query string");
                    }
                }
            }
        }
        return query.get(name);
    }

    /**
     * The request body as a JSON object; an empty body is an empty object
     */
    JsonObject body() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        try (InputStream in = exchange.getRequestBody()) {
            int read;
            while ((read = in.read(buffer)) != -1) {
                bytes.write(buffer, 0, read);
                if (bytes.size() > MAX_BODY_BYTES) {
                    throw new GatewayException(413, "body_too_large", "Request bodies are limited to " + MAX_BODY_BYTES + " bytes");
                }
            }
        }
        String text = new String(bytes.toByteArray(), StandardCharsets.UTF_8).trim();
        if (text.isEmpty()) {
            return new JsonObject();
        }
        try {
            JsonElement json = JsonParser.parseString(text);
            if (!json.isJsonObject()) {
                throw new IllegalArgumentException("The request body must be a JSON object");
            }
            return json.getAsJsonObject();
        } catch (JsonParseException e) {
            throw new IllegalArgumentException("The request body is not valid JSON");
        }
    }

    boolean responded() {
        return responded;
    }

    void json(int status, Object body) throws IOException {
        sendJson(status, gson.toJson(body));
    }

    /**
     * Sends JSON text that is already encoded (events keep their data as encoded text)
     */
    void sendJson(int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        responded = true;
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    void empty(int status) throws IOException {
        responded = true;
        exchange.sendResponseHeaders(status, -1);
    }

    /**
     * Starts a server-sent event stream; the caller writes events and closes the exchange
     */
    OutputStream eventStream() throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "text/event-stream; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-cache");
        responded = true;
        exchange.sendResponseHeaders(200, 0);
        return exchange.getResponseBody();
    }

    void close() {
        exchange.close();
    }
}
