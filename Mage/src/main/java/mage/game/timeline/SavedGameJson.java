package mage.game.timeline;

import com.google.gson.*;
import mage.cards.decks.DeckCardLists;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A saved game as a file: what a new match needs to load it, complete on its own (MageServer.gameExportTimeline).
 * <pre>
 * {"savedGame": 1, "xmageVersion": "…", "gameType": "…", "deckType": "…", "turn": 7,
 *  "seats": [{"name": "…", "human": true, "deck": DeckCardLists}, …],
 *  "timeline": TimelineRecordJson}
 * </pre>
 * Seats are in the game's turn order, the order MatchOptions.setSavedGame takes them in: a match loads the file with
 * {@code options.setSavedGame(timeline(), seatNames())}, each player joining with their seat's deck.
 */
public final class SavedGameJson {

    public static final int FORMAT = 1;

    private static final Gson GSON = new Gson();

    private final JsonObject json;

    private SavedGameJson(JsonObject json) {
        this.json = json;
    }

    public static String write(TimelineRecord record, String xmageVersion, String gameType, String deckType, int turn,
                               List<String> seatNames, List<Boolean> humans, List<DeckCardLists> decks) {
        if (seatNames.size() != record.getPlayers().size() || decks.size() != seatNames.size() || humans.size() != seatNames.size()) {
            throw new IllegalArgumentException("one name, kind and deck per seat");
        }
        JsonObject saved = new JsonObject();
        saved.addProperty("savedGame", FORMAT);
        saved.addProperty("xmageVersion", xmageVersion);
        saved.addProperty("gameType", gameType);
        saved.addProperty("deckType", deckType);
        saved.addProperty("turn", turn);
        JsonArray seats = new JsonArray();
        for (int i = 0; i < seatNames.size(); i++) {
            JsonObject seat = new JsonObject();
            seat.addProperty("name", seatNames.get(i));
            seat.addProperty("human", humans.get(i));
            seat.add("deck", GSON.toJsonTree(decks.get(i)));
            seats.add(seat);
        }
        saved.add("seats", seats);
        saved.add("timeline", JsonParser.parseString(TimelineRecordJson.write(record)));
        return saved.toString();
    }

    /**
     * @throws IllegalArgumentException when the text is not a saved game of this format
     */
    public static SavedGameJson read(String text) {
        try {
            JsonObject json = JsonParser.parseString(text).getAsJsonObject();
            int format = json.get("savedGame").getAsInt();
            if (format != FORMAT) {
                throw new IllegalArgumentException("saved game format " + format + ", this XMage reads " + FORMAT);
            }
            SavedGameJson saved = new SavedGameJson(json);
            if (saved.seatNames().size() != saved.decks().size() || !json.get("timeline").isJsonObject()) {
                throw new IllegalArgumentException("not a saved game: seats or timeline missing");
            }
            return saved;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("not a saved game: " + e, e);
        }
    }

    public String xmageVersion() {
        return text("xmageVersion");
    }

    public String gameType() {
        return text("gameType");
    }

    public String deckType() {
        return text("deckType");
    }

    /**
     * The saved game's timeline, as MatchOptions.setSavedGame takes it (TimelineRecordJson).
     */
    public String timeline() {
        return json.get("timeline").toString();
    }

    public List<String> seatNames() {
        List<String> names = new ArrayList<>();
        json.getAsJsonArray("seats").forEach(seat -> names.add(seat.getAsJsonObject().get("name").getAsString()));
        return Collections.unmodifiableList(names);
    }

    /**
     * Whether each seat was a human player (else an XMage AI, which a loading match seats as AI again).
     */
    public List<Boolean> humans() {
        List<Boolean> humans = new ArrayList<>();
        json.getAsJsonArray("seats").forEach(seat -> {
            JsonElement human = seat.getAsJsonObject().get("human");
            humans.add(human == null || human.getAsBoolean());
        });
        return Collections.unmodifiableList(humans);
    }

    public List<DeckCardLists> decks() {
        List<DeckCardLists> decks = new ArrayList<>();
        json.getAsJsonArray("seats").forEach(seat -> decks.add(GSON.fromJson(seat.getAsJsonObject().get("deck"), DeckCardLists.class)));
        return Collections.unmodifiableList(decks);
    }

    private String text(String name) {
        JsonElement value = json.get(name);
        return value == null || value.isJsonNull() ? null : value.getAsString();
    }
}
