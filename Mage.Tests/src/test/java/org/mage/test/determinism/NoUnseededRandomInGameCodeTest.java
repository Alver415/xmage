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
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Guard for deterministic games: rules code (cards and engine) must take randomness from
 * game.getRandom() (see mage.util.GameRandom), never from the JVM-wide RandomUtil or an unseeded source.
 * <p>
 * Code outside a game (boosters, drafts, tournaments, deck building) and AI decision making
 * legitimately use RandomUtil and are excluded below.
 */
public class NoUnseededRandomInGameCodeTest {

    private static final Pattern FORBIDDEN = Pattern.compile(
            "RandomUtil\\.(nextInt|nextBoolean|nextDouble|randomFromCollection|getRandom)\\("
                    + "|Collections\\.shuffle\\([^,()]+\\)" // shuffle without an explicit random source
                    + "|new Random\\(|new SecureRandom\\(|Math\\.random\\(|ThreadLocalRandom\\."
    );

    // rules code roots, relative to Mage.Tests
    private static final List<String> ROOTS = Arrays.asList(
            "../Mage.Sets/src/mage/cards",
            "../Mage/src/main/java/mage/abilities",
            "../Mage/src/main/java/mage/cards",
            "../Mage/src/main/java/mage/choices",
            "../Mage/src/main/java/mage/game",
            "../Mage/src/main/java/mage/players",
            "../Mage/src/main/java/mage/target"
    );

    // outside of games, or AI-only: allowed to use RandomUtil (paths with forward slashes)
    private static final List<String> EXCLUDED = Arrays.asList(
            "Mage/src/main/java/mage/cards/repository/", // card/token database (token image picks are cosmetic)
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

    @Test
    public void test_RulesCodeUsesGameRandom() throws IOException {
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
                if (EXCLUDED.stream().anyMatch(unixPath::contains)) {
                    continue;
                }
                scannedFiles++;
                List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    String line = lines.get(i);
                    String code = line.trim();
                    if (code.startsWith("//") || code.startsWith("*")) {
                        continue;
                    }
                    if (FORBIDDEN.matcher(line).find()) {
                        violations.add(unixPath.replace("../", "") + ":" + (i + 1) + ": " + code);
                    }
                }
            }
        }
        Assert.assertTrue("scanned too few files, wrong roots? " + scannedFiles, scannedFiles > 1000);
        if (!violations.isEmpty()) {
            Assert.fail("Rules code must use game.getRandom() (deterministic, seeded per game), not unseeded random. "
                    + "AI decisions and non-game code may use RandomUtil: add them to EXCLUDED with a reason.\n"
                    + String.join("\n", violations));
        }
    }
}
