package mage.game.timeline;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mage.cards.Card;
import mage.cards.decks.DeckCardLists;
import mage.cards.repository.CardInfo;
import mage.cards.repository.CardRepository;
import mage.util.ObjectIds;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A saved tournament as a file: its packs, every branch of its timeline and the games played on it, complete on its own
 * (MageServer.tournamentExportTimeline).
 * <pre>
 * {"savedTournament": 1, "xmageVersion": "…", "tournamentType": "…", "sets": ["DOM", …], "cube": "…",
 *  "gameType": "…", "deckType": "…", "seats": [{"name": "…", "human": true}, …], "seed": 123, "limited": true, "pickCount": 45,
 *  "boosters": [round: [seat: ["DOM 12", …], …], …],
 *  "branches": [{"id": 0, "parent": -1, "forkPoint": 0, "points": [
 *      {"booster": 1, "card": 1, "picks": [17, …]}, …, {"decks": [DeckCardLists, …]}]}, …],
 *  "position": {"branch": 0, "point": 12},
 *  "games": [{"branch": 0, "point": 46, "game": SavedGameJson}, …]}
 * </pre>
 * The packs are written out, so a later XMage version that opens other ones from the same seed loads the same tournament.
 * A pick is the number of the card, counted through all packs. A new tournament loads the file with
 * TournamentOptions.setSavedTournament, with a player for each seat's name.
 */
public final class SavedTournamentJson {

    public static final int FORMAT = 1;

    private static final Gson GSON = new Gson();

    private final JsonObject json;

    private SavedTournamentJson(JsonObject json) {
        this.json = json;
    }

    /**
     * What a client needs to make a tournament that loads the file, see the getters.
     */
    public static final class Header {
        public String xmageVersion;
        public String tournamentType;
        public List<String> sets;
        public String cube;
        public String gameType;
        public String deckType;
    }

    /**
     * @param games the games the tournament was in, as saved games (SavedGameJson), by their position
     */
    public static String write(TournamentTimeline timeline, Header header, List<String> seatNames, List<Boolean> humans,
                               Map<TimelinePosition, String> games) {
        JsonObject saved = GSON.toJsonTree(header).getAsJsonObject();
        saved.addProperty("savedTournament", FORMAT);
        JsonArray seats = new JsonArray();
        for (int i = 0; i < seatNames.size(); i++) {
            JsonObject seat = new JsonObject();
            seat.addProperty("name", seatNames.get(i));
            seat.addProperty("human", humans.get(i));
            seats.add(seat);
        }
        saved.add("seats", seats);
        saved.addProperty("seed", timeline.getSeed());
        synchronized (timeline) {
            if (!timeline.isOpen()) {
                throw new IllegalStateException("the tournament didn't begin yet");
            }
            saved.addProperty("limited", timeline.isLimited());
            saved.addProperty("pickCount", timeline.getPickCount());
            Map<UUID, Integer> numbers = new HashMap<>();
            JsonArray rounds = new JsonArray();
            for (List<List<Card>> round : timeline.getBoosters()) {
                JsonArray boosters = new JsonArray();
                for (List<Card> booster : round) {
                    JsonArray cards = new JsonArray();
                    for (Card card : booster) {
                        numbers.put(card.getId(), numbers.size());
                        cards.add(card.getExpansionSetCode() + ' ' + card.getCardNumber());
                    }
                    boosters.add(cards);
                }
                rounds.add(boosters);
            }
            saved.add("boosters", rounds);
            JsonArray branches = new JsonArray();
            for (TimelineBranch<TournamentPoint> branch : timeline.getBranches()) {
                branches.add(writeBranch(branch, numbers));
            }
            saved.add("branches", branches);
            saved.add("position", writePosition(timeline.getPosition()));
        }
        JsonArray savedGames = new JsonArray();
        games.forEach((position, game) -> {
            JsonObject savedGame = writePosition(position);
            savedGame.add("game", JsonParser.parseString(game));
            savedGames.add(savedGame);
        });
        saved.add("games", savedGames);
        return saved.toString();
    }

    private static JsonObject writeBranch(TimelineBranch<TournamentPoint> branch, Map<UUID, Integer> numbers) {
        JsonObject saved = new JsonObject();
        saved.addProperty("id", branch.getId());
        saved.addProperty("parent", branch.getParentId());
        saved.addProperty("forkPoint", branch.getForkPoint());
        JsonArray points = new JsonArray();
        for (TournamentPoint point : branch.getPoints()) {
            JsonObject savedPoint = new JsonObject();
            if (point.getKind() == TournamentPoint.Kind.PICK) {
                savedPoint.addProperty("booster", point.getBoosterNum());
                savedPoint.addProperty("card", point.getCardNum());
                JsonArray picks = new JsonArray();
                point.getPicks().forEach(card -> picks.add(numbers.get(card.getId())));
                savedPoint.add("picks", picks);
            } else {
                savedPoint.add("decks", GSON.toJsonTree(point.getDecks()));
            }
            points.add(savedPoint);
        }
        saved.add("points", points);
        return saved;
    }

    private static JsonObject writePosition(TimelinePosition position) {
        JsonObject saved = new JsonObject();
        saved.addProperty("branch", position.getBranch());
        saved.addProperty("point", position.getPoint());
        return saved;
    }

    /**
     * @throws IllegalArgumentException when the text is not a saved tournament of this format
     */
    public static SavedTournamentJson read(String text) {
        try {
            JsonObject json = JsonParser.parseString(text).getAsJsonObject();
            int format = json.get("savedTournament").getAsInt();
            if (format != FORMAT) {
                throw new IllegalArgumentException("saved tournament format " + format + ", this XMage reads " + FORMAT);
            }
            SavedTournamentJson saved = new SavedTournamentJson(json);
            if (saved.seatNames().isEmpty() || !json.get("boosters").isJsonArray() || json.getAsJsonArray("branches").size() == 0) {
                throw new IllegalArgumentException("not a saved tournament: seats, packs or branches missing");
            }
            return saved;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("not a saved tournament: " + e, e);
        }
    }

    public Header header() {
        return GSON.fromJson(json, Header.class);
    }

    public long seed() {
        return json.get("seed").getAsLong();
    }

    /**
     * The players' names, in the tournament's seat order.
     */
    public List<String> seatNames() {
        List<String> names = new ArrayList<>();
        json.getAsJsonArray("seats").forEach(seat -> names.add(seat.getAsJsonObject().get("name").getAsString()));
        return Collections.unmodifiableList(names);
    }

    /**
     * Whether each seat was a human player (else an XMage AI or draft bot).
     */
    public List<Boolean> humans() {
        List<Boolean> humans = new ArrayList<>();
        json.getAsJsonArray("seats").forEach(seat -> humans.add(seat.getAsJsonObject().get("human").getAsBoolean()));
        return Collections.unmodifiableList(humans);
    }

    /**
     * The games the tournament was in, as saved games (SavedGameJson), by their position.
     */
    public Map<TimelinePosition, String> games() {
        Map<TimelinePosition, String> games = new LinkedHashMap<>();
        json.getAsJsonArray("games").forEach(game ->
                games.put(readPosition(game.getAsJsonObject()), game.getAsJsonObject().get("game").toString()));
        return games;
    }

    /**
     * Puts the packs and the history into a new tournament's timeline, instead of TournamentTimeline.open.
     *
     * @throws IllegalArgumentException when they don't hold together, or have cards this XMage doesn't know
     */
    public void load(TournamentTimeline timeline) {
        try {
            List<Card> allCards = new ArrayList<>();
            List<List<List<Card>>> boosters = new ArrayList<>();
            try (ObjectIds.Scope ignored = timeline.use("saved boosters")) {
                for (JsonElement round : json.getAsJsonArray("boosters")) {
                    List<List<Card>> roundBoosters = new ArrayList<>();
                    for (JsonElement cards : round.getAsJsonArray()) {
                        List<Card> booster = new ArrayList<>();
                        cards.getAsJsonArray().forEach(card -> booster.add(readCard(card.getAsString())));
                        allCards.addAll(booster);
                        roundBoosters.add(booster);
                    }
                    boosters.add(roundBoosters);
                }
            }
            Map<Integer, TimelineBranch<TournamentPoint>> branches = new LinkedHashMap<>();
            for (JsonElement element : json.getAsJsonArray("branches")) {
                TimelineBranch<TournamentPoint> branch = readBranch(element.getAsJsonObject(), branches, allCards);
                branches.put(branch.getId(), branch);
            }
            timeline.load(boosters, json.get("pickCount").getAsInt(), json.get("limited").getAsBoolean(),
                    new ArrayList<>(branches.values()), readPosition(json.getAsJsonObject("position")));
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("the saved tournament is broken: " + e, e);
        }
    }

    private static Card readCard(String text) {
        int space = text.indexOf(' ');
        CardInfo info = CardRepository.instance.findCard(text.substring(0, space), text.substring(space + 1));
        if (info == null) {
            throw new IllegalArgumentException("the saved tournament has a card this XMage doesn't know: " + text);
        }
        return info.createCard();
    }

    private static TimelineBranch<TournamentPoint> readBranch(JsonObject saved, Map<Integer, TimelineBranch<TournamentPoint>> before,
                                                              List<Card> allCards) {
        int parentId = saved.get("parent").getAsInt();
        TimelineBranch<TournamentPoint> parent = before.get(parentId);
        if ((parent == null) != before.isEmpty()) {
            throw new IllegalArgumentException("branch " + saved.get("id") + " comes before its parent " + parentId);
        }
        TimelineBranch<TournamentPoint> branch = new TimelineBranch<>(saved.get("id").getAsInt(), parent, saved.get("forkPoint").getAsInt());
        for (JsonElement element : saved.getAsJsonArray("points")) {
            JsonObject point = element.getAsJsonObject();
            if (point.has("picks")) {
                List<Card> picks = new ArrayList<>();
                point.getAsJsonArray("picks").forEach(number -> picks.add(allCards.get(number.getAsInt())));
                branch.addPoint(TournamentPoint.pick(point.get("booster").getAsInt(), point.get("card").getAsInt(), picks));
            } else {
                List<DeckCardLists> decks = new ArrayList<>();
                point.getAsJsonArray("decks").forEach(deck -> decks.add(GSON.fromJson(deck, DeckCardLists.class)));
                branch.addPoint(TournamentPoint.decks(decks));
            }
        }
        branch.setAnnounced();
        return branch;
    }

    private static TimelinePosition readPosition(JsonObject saved) {
        return new TimelinePosition(saved.get("branch").getAsInt(), saved.get("point").getAsInt());
    }
}
