package mage.game.match;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which deck types and game types belong together, for every client and the server alike: a Commander deck type
 * needs a Commander game type and the other way round, and so on for the other variants. Deck and game types not
 * named here go with any other.
 *
 * @author alver415
 */
public final class MatchOptionsCheck {

    private static final String COMMANDER_PROBLEM = "Deck type Commander needs also a Commander game type";

    /**
     * Deck type => the start of the game type names it needs, and the problem shown otherwise.
     */
    private static final Map<String, String[]> DECK_NEEDS_GAME = new LinkedHashMap<>();
    /**
     * Game type => the deck types it takes, and the problem shown otherwise.
     */
    private static final Map<String, Set<String>> GAME_TAKES_DECKS = new LinkedHashMap<>();
    private static final Map<String, String> GAME_PROBLEMS = new LinkedHashMap<>();

    static {
        for (String deck : Arrays.asList("Variant Magic - Commander", "Variant Magic - Duel Commander",
                "Variant Magic - MTGO 1v1 Commander", "Variant Magic - Centurion Commander",
                "Variant Magic - Penny Dreadful Commander", "Limited - Commander")) {
            DECK_NEEDS_GAME.put(deck, new String[]{"Commander", COMMANDER_PROBLEM});
        }
        DECK_NEEDS_GAME.put("Variant Magic - Freeform Commander", new String[]{"Freeform Commander",
                "Deck type Freeform Commander needs also a Freeform Commander game type"});
        DECK_NEEDS_GAME.put("Variant Magic - Freeform Unlimited Commander", new String[]{"Freeform Unlimited Commander",
                "Deck type Freeform+ Commander needs also a Freeform Unlimited Commander game type"});
        for (String deck : Arrays.asList("Variant Magic - Brawl", "Variant Magic - Duel Brawl")) {
            DECK_NEEDS_GAME.put(deck, new String[]{"Brawl", "Deck type Brawl needs also a Brawl game type"});
        }
        DECK_NEEDS_GAME.put("Variant Magic - Tiny Leaders", new String[]{"Tiny Leaders",
                "Deck type Tiny Leaders needs also a Tiny Leaders game type"});
        DECK_NEEDS_GAME.put("Variant Magic - Momir Basic", new String[]{"Momir Basic",
                "Deck type Momir Basic needs also a Momir Basic game type"});
        DECK_NEEDS_GAME.put("Variant Magic - Oathbreaker", new String[]{"Oathbreaker",
                "Deck type Oathbreaker needs also a Oathbreaker game type"});

        takes(COMMANDER_PROBLEM, Arrays.asList("Commander Two Player Duel", "Commander Free For All"),
                "Variant Magic - Commander", "Variant Magic - Duel Commander", "Variant Magic - MTGO 1v1 Commander",
                "Variant Magic - Centurion Commander", "Variant Magic - Freeform Commander",
                "Variant Magic - Penny Dreadful Commander", "Limited - Commander");
        takes("Deck type Freeform Commander needs also a Freeform Commander game type",
                Arrays.asList("Freeform Commander Two Player Duel", "Freeform Commander Free For All"),
                "Variant Magic - Freeform Commander");
        takes("Deck type Freeform Unlimited Commander needs also a Freeform Unlimited Commander game type",
                Collections.singletonList("Freeform Unlimited Commander"),
                "Variant Magic - Freeform Unlimited Commander");
        takes("Deck type Brawl needs also a Brawl game type",
                Arrays.asList("Brawl Two Player Duel", "Brawl Free For All"),
                "Variant Magic - Brawl", "Variant Magic - Duel Brawl");
        takes("Deck type Tiny Leaders needs also a Tiny Leaders game type",
                Collections.singletonList("Tiny Leaders Two Player Duel"),
                "Variant Magic - Tiny Leaders");
        takes("Deck type Oathbreaker needs also a Oathbreaker game type",
                Arrays.asList("Oathbreaker Two Player Duel", "Oathbreaker Free For All"),
                "Variant Magic - Oathbreaker");
    }

    private MatchOptionsCheck() {
    }

    private static void takes(String problem, List<String> gameTypes, String... deckTypes) {
        for (String gameType : gameTypes) {
            GAME_TAKES_DECKS.put(gameType, new HashSet<>(Arrays.asList(deckTypes)));
            GAME_PROBLEMS.put(gameType, problem);
        }
    }

    /**
     * What is wrong with the options' pair of game type and deck type: nothing (an empty list) when they go together.
     */
    public static List<String> problems(MatchOptions options) {
        return problems(options.getGameType(), options.getDeckType());
    }

    /**
     * What is wrong with this pair of game type and deck type: nothing (an empty list) when they go together.
     */
    public static List<String> problems(String gameType, String deckType) {
        List<String> problems = new ArrayList<>();
        if (gameType == null || deckType == null) {
            return problems;
        }
        String[] needed = DECK_NEEDS_GAME.get(deckType);
        if (needed != null && !gameType.startsWith(needed[0])) {
            problems.add(needed[1]);
        }
        Set<String> taken = GAME_TAKES_DECKS.get(gameType);
        if (taken != null && !taken.contains(deckType)) {
            String problem = GAME_PROBLEMS.get(gameType);
            if (!problems.contains(problem)) {
                problems.add(problem);
            }
        }
        return problems;
    }

    /**
     * Whether this game type and deck type go together.
     */
    public static boolean fits(String gameType, String deckType) {
        return problems(gameType, deckType).isEmpty();
    }

    /**
     * Whether a match with this deck type is limited (limited-style sideboarding): Limited deck types, and Freeform
     * Unlimited Commander for its unlimited basic lands.
     */
    public static boolean isLimited(String deckType) {
        return deckType != null && (deckType.startsWith("Limited")
                || deckType.startsWith("Variant Magic - Freeform Unlimited Commander"));
    }
}
