package org.mage.test.determinism;

import org.junit.Assert;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Guard for deterministic games: rules code (cards and engine) must take
 * - randomness from game.getRandom() (see mage.util.GameRandom), never from the JVM-wide RandomUtil or an unseeded source;
 * - new object ids from ObjectIds.newId() (see mage.util.ObjectIds), never from UUID.randomUUID().
 * <p>
 * Code outside a game (boosters, drafts, tournaments, deck building) and AI decision making are excluded below.
 */
public class NoUnseededRandomInGameCodeTest {

    // rules code roots, relative to Mage.Tests
    private static final List<String> ROOTS = Arrays.asList(
            "../Mage.Sets/src/mage/cards",
            "../Mage/src/main/java/mage/abilities",
            "../Mage/src/main/java/mage/cards",
            "../Mage/src/main/java/mage/choices",
            "../Mage/src/main/java/mage/designations",
            "../Mage/src/main/java/mage/game",
            "../Mage/src/main/java/mage/players",
            "../Mage/src/main/java/mage/target"
    );

    private static final Pattern UNSEEDED_RANDOM = Pattern.compile(
            "RandomUtil\\.(nextInt|nextBoolean|nextDouble|randomFromCollection|getRandom)\\("
                    + "|Collections\\.shuffle\\([^,()]+\\)" // shuffle without an explicit random source
                    + "|new Random\\(|new SecureRandom\\(|Math\\.random\\(|ThreadLocalRandom\\."
    );

    // outside of games, or AI-only: allowed to use RandomUtil (paths with forward slashes)
    private static final List<String> UNSEEDED_RANDOM_EXCLUDED = Arrays.asList(
            "Mage/src/main/java/mage/cards/repository/", // card/token database (token images are picked from ids)
            "Mage/src/main/java/mage/cards/ExpansionSet.java", // boosters
            "Mage/src/main/java/mage/cards/Sets.java", // boosters
            "Mage/src/main/java/mage/game/draft/",
            "Mage/src/main/java/mage/game/tournament/",
            "Mage/src/main/java/mage/game/match/", // seat order before games exist
            "Mage/src/main/java/mage/game/jumpstart/", // deck generation
            "Mage/src/main/java/mage/choices/ChoiceImpl.java", // setRandomChoice is AI-only
            "Mage/src/main/java/mage/target/TargetOptimization.java", // AI target pruning
            "Mage.Sets/src/mage/cards/m/MagesContest.java" // AI bid inside card code
    );

    private static final Pattern RANDOM_ID = Pattern.compile("UUID\\.randomUUID\\(");

    // ids of things that exist outside or before a game (paths with forward slashes)
    private static final List<String> RANDOM_ID_EXCLUDED = Arrays.asList(
            "Mage/src/main/java/mage/game/GameImpl.java", // the game's own id
            "Mage/src/main/java/mage/game/Table.java",
            "Mage/src/main/java/mage/game/Team.java",
            "Mage/src/main/java/mage/game/draft/",
            "Mage/src/main/java/mage/game/tournament/",
            "Mage/src/main/java/mage/game/match/",
            "Mage/src/main/java/mage/players/PlayerImpl.java" // players join tables before the game exists
    );

    @Test
    public void test_RulesCodeUsesGameRandom() throws IOException {
        assertNoMatches(UNSEEDED_RANDOM, UNSEEDED_RANDOM_EXCLUDED,
                "Rules code must use game.getRandom() (deterministic, seeded per game), not unseeded random. "
                        + "AI decisions and non-game code may use RandomUtil: add them to UNSEEDED_RANDOM_EXCLUDED with a reason.");
    }

    @Test
    public void test_RulesCodeUsesDeterministicIds() throws IOException {
        assertNoMatches(RANDOM_ID, RANDOM_ID_EXCLUDED,
                "Rules code must create ids with ObjectIds.newId() (deterministic per game), not UUID.randomUUID(). "
                        + "Constants shared by all games: ObjectIds.staticId or ObjectIds.createStatic. "
                        + "Ids of things outside a game: add them to RANDOM_ID_EXCLUDED with a reason.");
    }

    // static fields holding objects with ids (filters have none), alone or in an array, list or map: a class is
    // initialized in whichever game uses it first, so a plain "new" there would take ids from that game's sequence
    // (a CopyApplier makes its objects later, in the game that applies it)
    private static final Pattern STATIC_FIELD = Pattern.compile("^\\s+(private |protected |public )?static (?!(final )?CopyApplier)(final )?[A-Za-z<>?,\\[\\] ]+ \\w+ *(=|$)");
    private static final Pattern NEW_OBJECT_WITH_ID = Pattern.compile(
            "new (?!Filter)\\w*(Effect|Ability|Cost|Costs|CostsImpl|Token|Emblem|Mode|Modes|Card)(<[^>]*>)?\\("
                    + "|\\.make\\w*Cost\\("
    );

    @Test
    public void test_StaticObjectsUseCreateStatic() throws IOException {
        assertNoMatches(NoUnseededRandomInGameCodeTest::createsStaticObjectWithId, Collections.emptyList(),
                "Static fields with abilities, effects, costs or tokens must be created with "
                        + "ObjectIds.createStatic(\"Owner.field\", () -> new ...): class loading happens in whichever "
                        + "game comes first, and must not take ids from that game.");
    }

    private static boolean createsStaticObjectWithId(List<String> lines, int index) {
        if (!STATIC_FIELD.matcher(lines.get(index)).find()) {
            return false;
        }
        // the whole declaration, which may take several lines: up to the ";" outside of all brackets
        StringBuilder field = new StringBuilder();
        int depth = 0;
        for (int i = index; i < lines.size(); i++) {
            String line = lines.get(i).replaceAll("\"[^\"]*\"", "\"\""); // texts may have brackets of their own
            field.append(line).append('\n');
            depth += line.chars().map(c -> c == '(' || c == '{' ? 1 : c == ')' || c == '}' ? -1 : 0).sum();
            if (depth == 0 && line.contains(";")) {
                break;
            }
        }
        return NEW_OBJECT_WITH_ID.matcher(field).find() && field.indexOf("ObjectIds.createStatic(") < 0;
    }

    // instance fields initialized with abilities, effects or tokens: the initializer runs again in the copy
    // constructor, so every copy of the game state (saveState at each priority, rollbacks, replays) would get a
    // new object with new ids instead of a copy of the original
    private static final Pattern INSTANCE_FIELD_WITH_ID = Pattern.compile(
            "^    (private|protected|public) (?!static )(final )?[A-Za-z<>?, ]+ \\w+ *= *new (?!Filter)\\w*(Ability|Effect|Token)(<[^>]*>)?\\("
    );

    @Test
    public void test_InstanceFieldsAreCopiedNotRecreated() throws IOException {
        assertNoMatches(INSTANCE_FIELD_WITH_ID, Collections.emptyList(),
                "Fields with abilities, effects or tokens must be set in the constructor and copied in the copy "
                        + "constructor (this.field = other.field.copy()), not set by a field initializer: that runs "
                        + "again for every copy of the game and makes a different object with new ids.");
    }

    private static void assertNoMatches(Pattern forbidden, List<String> excluded, String message) throws IOException {
        assertNoMatches((lines, index) -> forbidden.matcher(lines.get(index)).find(), excluded, message);
    }

    private static void assertNoMatches(BiPredicate<List<String>, Integer> forbidden, List<String> excluded, String message) throws IOException {
        List<String> violations = new ArrayList<>();
        int scannedFiles = 0;
        for (String root : ROOTS) {
            Path rootPath = Paths.get(root);
            Assert.assertTrue("source root not found (run from Mage.Tests): " + rootPath.toAbsolutePath(), Files.isDirectory(rootPath));
            List<Path> files;
            try (Stream<Path> walk = Files.walk(rootPath)) {
                files = walk.filter(p -> p.toString().endsWith(".java")).collect(Collectors.toList());
            }
            for (Path file : files) {
                String unixPath = file.toString().replace('\\', '/');
                if (excluded.stream().anyMatch(unixPath::contains)) {
                    continue;
                }
                scannedFiles++;
                List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    String code = lines.get(i).trim();
                    if (code.startsWith("//") || code.startsWith("*")) {
                        continue;
                    }
                    if (forbidden.test(lines, i)) {
                        violations.add(unixPath.replace("../", "") + ":" + (i + 1) + ": " + code);
                    }
                }
            }
        }
        Assert.assertTrue("scanned too few files, wrong roots? " + scannedFiles, scannedFiles > 1000);
        if (!violations.isEmpty()) {
            Assert.fail(message + "\n" + String.join("\n", violations));
        }
    }
}
