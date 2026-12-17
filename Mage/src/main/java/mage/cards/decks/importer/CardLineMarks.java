package mage.cards.decks.importer;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deck import: marks that deck sites add to card lines of their text exports, e.g. from archidekt.com:
 * <pre>
 * 1x Sol Ring (c21) 263 [Ramp]
 * 1x Atraxa, Praetors' Voice (cm2) 10 *CMDR* [Commander{top}]
 * 1x Llanowar Elves (dom) 168 [Maybeboard{noDeck}{noPrice}]
 * </pre>
 * Reads them and leaves a plain line ("1 Sol Ring (c21) 263") for the importer.
 *
 * @author Alex Alvarez
 */
final class CardLineMarks {

    private static final Pattern AMOUNT_WITH_X = Pattern.compile("^(\\d+)x\\s+", Pattern.CASE_INSENSITIVE);
    private static final Pattern CATEGORIES = Pattern.compile("\\s*\\[([^\\]]*)\\]\\s*$");
    private static final Pattern CATEGORY_FLAG = Pattern.compile("\\{([^}]*)\\}");
    private static final String COMMANDER_MARK = "*CMDR*";

    private final String line;
    private final boolean commander;
    private final boolean sideboard;
    private final boolean excluded;

    private CardLineMarks(String line, boolean commander, boolean sideboard, boolean excluded) {
        this.line = line;
        this.commander = commander;
        this.sideboard = sideboard;
        this.excluded = excluded;
    }

    static CardLineMarks read(String text) {
        String line = text.trim();
        boolean commander = false;
        boolean sideboard = false;
        boolean excluded = false;

        // categories: [Ramp,Draw] or [Commander{top}]; flags in braces, {noDeck} means not part of the deck
        Matcher categories = CATEGORIES.matcher(line);
        if (categories.find()) {
            for (String category : categories.group(1).split(",")) {
                Matcher flag = CATEGORY_FLAG.matcher(category);
                while (flag.find()) {
                    if ("nodeck".equals(flag.group(1).trim().toLowerCase(Locale.ENGLISH))) {
                        excluded = true;
                    }
                }
                String name = CATEGORY_FLAG.matcher(category).replaceAll("").trim().toLowerCase(Locale.ENGLISH);
                if ("commander".equals(name)) {
                    commander = true;
                } else if ("sideboard".equals(name)) {
                    sideboard = true;
                } else if ("maybeboard".equals(name)) {
                    excluded = true;
                }
            }
            line = line.substring(0, categories.start());
        }

        if (line.contains(COMMANDER_MARK)) {
            commander = true;
            line = line.replace(COMMANDER_MARK, " ");
        }

        line = AMOUNT_WITH_X.matcher(line.trim()).replaceFirst("$1 ");
        line = line.replaceAll("\\s{2,}", " ").trim();
        return new CardLineMarks(line, commander, sideboard, excluded);
    }

    /**
     * The card line without marks
     */
    String getLine() {
        return line;
    }

    boolean isCommander() {
        return commander;
    }

    boolean isSideboard() {
        return sideboard;
    }

    /**
     * Considered for the deck but not in it (a maybeboard)
     */
    boolean isExcluded() {
        return excluded;
    }
}
