package mage.game.timeline;

import com.google.gson.*;
import mage.constants.PhaseStep;
import mage.players.DecisionLog;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A TimelineRecord as JSON, to keep in a file (a saved game). Only the values decisions record are written (null,
 * booleans, whole numbers, text, ids, the engine's enums, lists and arrays of them); anything else is refused, and so
 * nothing is ever read back by Java deserialization: a saved game from someone else is plain data.
 * <p>
 * <pre>
 * {"format": 1, "randomSeed": "…", "idSeed": "…", "players": ["id", …], "chooser": "id" or null,
 *  "branches": [{"id": 0, "parent": -1, "forkPoint": 0, "forkEntry": 0,
 *                "entries": [{"k": "BEGIN", "p": "id", "n": "priority", "v": [value, …]}, …],
 *                "points": [{"index": 0, "entry": 0, "turn": 1, "step": "UPKEEP", "active": "id", "player": "id",
 *                            "decision": "priority", "log": […], "logAfter": […]}, …]}, …],
 *  "position": {"branch": 0, "point": 12}}
 * </pre>
 * Values: null, true/false, numbers (ints), strings, {"id": "…"} (a UUID), {"enum": "mage.constants.ManaType",
 * "name": "RED"}, [..] (a list), {"array": [..]} (an array).
 */
public final class TimelineRecordJson {

    public static final int FORMAT = 2;

    private static final Gson GSON = new GsonBuilder().serializeNulls().create();

    private TimelineRecordJson() {
    }

    public static String write(TimelineRecord record) {
        JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT);
        root.addProperty("randomSeed", Long.toString(record.getRandomSeed()));
        root.addProperty("idSeed", Long.toString(record.getIdSeed()));
        JsonArray players = new JsonArray();
        record.getPlayers().forEach(id -> players.add(id.toString()));
        root.add("players", players);
        JsonArray humans = new JsonArray();
        record.getHumans().forEach(id -> humans.add(id.toString()));
        root.add("humans", humans);
        root.add("chooser", id(record.getChoosingPlayerId()));
        JsonArray branches = new JsonArray();
        for (TimelineRecord.Branch branch : record.getBranches()) {
            JsonObject json = new JsonObject();
            json.addProperty("id", branch.getId());
            json.addProperty("parent", branch.getParentId());
            json.addProperty("forkPoint", branch.getForkPoint());
            json.addProperty("forkEntry", branch.getForkEntry());
            JsonArray entries = new JsonArray();
            for (DecisionLog.Entry entry : branch.getEntries()) {
                JsonObject e = new JsonObject();
                e.addProperty("k", entry.getKind().name());
                e.add("p", id(entry.getPlayerId()));
                e.addProperty("n", entry.getName());
                JsonArray values = new JsonArray();
                entry.getValues().forEach(value -> values.add(value(value)));
                e.add("v", values);
                entries.add(e);
            }
            json.add("entries", entries);
            JsonArray points = new JsonArray();
            for (TimelinePoint point : branch.getPoints()) {
                JsonObject p = new JsonObject();
                p.addProperty("index", point.getIndex());
                p.addProperty("entry", point.getEntryIndex());
                p.addProperty("turn", point.getTurn());
                p.add("step", point.getStep() == null ? JsonNull.INSTANCE : new JsonPrimitive(point.getStep().name()));
                p.add("active", id(point.getActivePlayerId()));
                p.add("player", id(point.getPlayerId()));
                p.addProperty("decision", point.getDecision());
                p.add("log", strings(point.getLog()));
                p.add("logAfter", strings(point.getLogAfter()));
                points.add(p);
            }
            json.add("points", points);
            branches.add(json);
        }
        root.add("branches", branches);
        JsonObject position = new JsonObject();
        position.addProperty("branch", record.getPosition().getBranch());
        position.addProperty("point", record.getPosition().getPoint());
        root.add("position", position);
        return GSON.toJson(root);
    }

    /**
     * @throws IllegalArgumentException when the text is not a saved timeline of this format
     */
    public static TimelineRecord read(String text) {
        try {
            JsonObject root = JsonParser.parseString(text).getAsJsonObject();
            int format = root.get("format").getAsInt();
            if (format != FORMAT) {
                throw new IllegalArgumentException("saved timeline format " + format + ", this XMage reads " + FORMAT);
            }
            List<UUID> players = new ArrayList<>();
            root.getAsJsonArray("players").forEach(id -> players.add(UUID.fromString(id.getAsString())));
            Set<UUID> humans = new LinkedHashSet<>();
            root.getAsJsonArray("humans").forEach(id -> humans.add(UUID.fromString(id.getAsString())));
            List<TimelineRecord.Branch> branches = new ArrayList<>();
            for (JsonElement element : root.getAsJsonArray("branches")) {
                JsonObject json = element.getAsJsonObject();
                List<DecisionLog.Entry> entries = new ArrayList<>();
                for (JsonElement e : json.getAsJsonArray("entries")) {
                    JsonObject entry = e.getAsJsonObject();
                    List<Serializable> values = new ArrayList<>();
                    entry.getAsJsonArray("v").forEach(value -> values.add(value(value)));
                    entries.add(DecisionLog.Entry.of(DecisionLog.Kind.valueOf(entry.get("k").getAsString()),
                            id(entry.get("p")), entry.get("n").getAsString(), values));
                }
                List<TimelinePoint> points = new ArrayList<>();
                for (JsonElement p : json.getAsJsonArray("points")) {
                    JsonObject point = p.getAsJsonObject();
                    JsonElement step = point.get("step");
                    points.add(new TimelinePoint(point.get("index").getAsInt(), point.get("entry").getAsInt(),
                            point.get("turn").getAsInt(), step == null || step.isJsonNull() ? null : PhaseStep.valueOf(step.getAsString()),
                            id(point.get("active")), id(point.get("player")), point.get("decision").getAsString(),
                            strings(point.getAsJsonArray("log")), strings(point.getAsJsonArray("logAfter"))));
                }
                branches.add(new TimelineRecord.Branch(json.get("id").getAsInt(), json.get("parent").getAsInt(),
                        json.get("forkPoint").getAsInt(), json.get("forkEntry").getAsInt(), entries, points));
            }
            JsonObject position = root.getAsJsonObject("position");
            return new TimelineRecord(Long.parseLong(root.get("randomSeed").getAsString()),
                    Long.parseLong(root.get("idSeed").getAsString()), players, humans, id(root.get("chooser")), branches,
                    new TimelinePosition(position.get("branch").getAsInt(), position.get("point").getAsInt()));
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("not a saved timeline: " + e, e);
        }
    }

    private static JsonElement id(UUID id) {
        return id == null ? JsonNull.INSTANCE : new JsonPrimitive(id.toString());
    }

    private static UUID id(JsonElement json) {
        return json == null || json.isJsonNull() ? null : UUID.fromString(json.getAsString());
    }

    private static JsonArray strings(List<String> lines) {
        JsonArray array = new JsonArray();
        lines.forEach(array::add);
        return array;
    }

    private static List<String> strings(JsonArray array) {
        List<String> lines = new ArrayList<>();
        if (array != null) {
            array.forEach(line -> lines.add(line.getAsString()));
        }
        return lines;
    }

    private static JsonElement value(Object value) {
        if (value == null) {
            return JsonNull.INSTANCE;
        }
        if (value instanceof Boolean) {
            return new JsonPrimitive((Boolean) value);
        }
        if (value instanceof Integer) {
            return new JsonPrimitive((Integer) value);
        }
        if (value instanceof String) {
            return new JsonPrimitive((String) value);
        }
        if (value instanceof UUID) {
            JsonObject json = new JsonObject();
            json.addProperty("id", value.toString());
            return json;
        }
        if (value instanceof Enum) {
            JsonObject json = new JsonObject();
            json.addProperty("enum", ((Enum<?>) value).getDeclaringClass().getName());
            json.addProperty("name", ((Enum<?>) value).name());
            return json;
        }
        if (value instanceof List) {
            JsonArray array = new JsonArray();
            ((List<?>) value).forEach(item -> array.add(value(item)));
            return array;
        }
        if (value instanceof Object[]) {
            JsonArray array = new JsonArray();
            for (Object item : (Object[]) value) {
                array.add(value(item));
            }
            JsonObject json = new JsonObject();
            json.add("array", array);
            return json;
        }
        throw new IllegalArgumentException("a decision recorded a " + value.getClass().getName() + ", which a saved timeline can't keep: " + value);
    }

    private static Serializable value(JsonElement json) {
        if (json == null || json.isJsonNull()) {
            return null;
        }
        if (json.isJsonPrimitive()) {
            JsonPrimitive primitive = json.getAsJsonPrimitive();
            if (primitive.isBoolean()) {
                return primitive.getAsBoolean();
            }
            if (primitive.isNumber()) {
                return primitive.getAsInt();
            }
            return primitive.getAsString();
        }
        if (json.isJsonArray()) {
            ArrayList<Serializable> list = new ArrayList<>();
            json.getAsJsonArray().forEach(item -> list.add(value(item)));
            return list;
        }
        JsonObject object = json.getAsJsonObject();
        if (object.has("id")) {
            return UUID.fromString(object.get("id").getAsString());
        }
        if (object.has("array")) {
            JsonArray array = object.getAsJsonArray("array");
            Serializable[] values = new Serializable[array.size()];
            for (int i = 0; i < values.length; i++) {
                values[i] = value(array.get(i));
            }
            return values;
        }
        if (object.has("enum")) {
            return enumValue(object.get("enum").getAsString(), object.get("name").getAsString());
        }
        throw new IllegalArgumentException("unknown value " + json);
    }

    // only the engine's own enums: a saved game names no other class
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Serializable enumValue(String className, String name) {
        if (!className.startsWith("mage.")) {
            throw new IllegalArgumentException("not an XMage enum: " + className);
        }
        try {
            Class<?> type = Class.forName(className, false, TimelineRecordJson.class.getClassLoader());
            if (!type.isEnum()) {
                throw new IllegalArgumentException("not an enum: " + className);
            }
            return (Serializable) Enum.valueOf((Class<Enum>) type, name);
        } catch (ClassNotFoundException e) {
            throw new IllegalArgumentException("unknown enum " + className, e);
        }
    }
}
