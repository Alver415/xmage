package mage.gateway.command;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A command's JSON arguments with typed, validated accessors. Every failure is an {@link IllegalArgumentException}
 * naming the argument.
 *
 * @author Alex Alvarez
 */
public final class Arguments {

    private final JsonObject json;
    private final Gson gson;

    public Arguments(JsonObject json, Gson gson) {
        this.json = json == null ? new JsonObject() : json;
        this.gson = gson;
    }

    public boolean has(String name) {
        JsonElement value = json.get(name);
        return value != null && !value.isJsonNull();
    }

    private JsonElement required(String name) {
        if (!has(name)) {
            throw new IllegalArgumentException("Missing argument '" + name + "'");
        }
        return json.get(name);
    }

    private String text(String name, JsonElement value, String expected) {
        if (!value.isJsonPrimitive()) {
            throw new IllegalArgumentException("Argument '" + name + "' must be " + expected);
        }
        return value.getAsString();
    }

    public UUID uuid(String name) {
        String value = text(name, required(name), "a UUID");
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Argument '" + name + "' must be a UUID", e);
        }
    }

    public UUID optionalUuid(String name) {
        return has(name) ? uuid(name) : null;
    }

    public String string(String name) {
        JsonElement value = required(name);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("Argument '" + name + "' must be a string");
        }
        return value.getAsString();
    }

    public String optionalString(String name) {
        return has(name) ? string(name) : null;
    }

    public boolean bool(String name) {
        JsonElement value = required(name);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException("Argument '" + name + "' must be true or false");
        }
        return value.getAsBoolean();
    }

    public boolean bool(String name, boolean fallback) {
        return has(name) ? bool(name) : fallback;
    }

    public int integer(String name) {
        long value = longValue(name);
        if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Argument '" + name + "' is out of range");
        }
        return (int) value;
    }

    public int integer(String name, int fallback) {
        return has(name) ? integer(name) : fallback;
    }

    public long longValue(String name) {
        JsonElement value = required(name);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Argument '" + name + "' must be a whole number");
        }
        double number = value.getAsDouble();
        if (number != Math.rint(number) || Double.isInfinite(number)) {
            throw new IllegalArgumentException("Argument '" + name + "' must be a whole number");
        }
        return value.getAsLong();
    }

    public <E extends Enum<E>> E enumValue(String name, Class<E> type) {
        String value = text(name, required(name), "one of " + names(type));
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Argument '" + name + "' must be one of " + names(type), e);
        }
    }

    public Set<UUID> uuidSet(String name) {
        Set<UUID> result = new LinkedHashSet<>();
        if (!has(name)) {
            return result;
        }
        JsonElement value = json.get(name);
        if (!value.isJsonArray()) {
            throw new IllegalArgumentException("Argument '" + name + "' must be a list of UUIDs");
        }
        JsonArray items = value.getAsJsonArray();
        for (JsonElement item : items) {
            try {
                result.add(UUID.fromString(item.getAsString()));
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("Argument '" + name + "' must be a list of UUIDs", e);
            }
        }
        return result;
    }

    /**
     * Decodes an XMage object such as a deck or match options; fields the JSON leaves out keep XMage's defaults
     */
    public <T> T object(String name, Class<T> type) {
        JsonElement value = required(name);
        if (!value.isJsonObject()) {
            throw new IllegalArgumentException("Argument '" + name + "' must be an object");
        }
        try {
            return gson.fromJson(value, type);
        } catch (JsonParseException | IllegalStateException | NumberFormatException e) {
            throw new IllegalArgumentException("Argument '" + name + "' is not a valid " + type.getSimpleName()
                    + ": " + e.getMessage(), e);
        }
    }

    public <T> T optionalObject(String name, Class<T> type) {
        return has(name) ? object(name, type) : null;
    }

    /**
     * The raw JSON value, or null when absent
     */
    public JsonElement raw(String name) {
        return has(name) ? json.get(name) : null;
    }

    private static <E extends Enum<E>> String names(Class<E> type) {
        StringBuilder names = new StringBuilder();
        for (E constant : type.getEnumConstants()) {
            if (names.length() > 0) {
                names.append(", ");
            }
            names.append(constant.name());
        }
        return names.toString();
    }
}
