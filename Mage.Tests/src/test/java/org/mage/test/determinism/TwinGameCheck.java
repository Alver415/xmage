package org.mage.test.determinism;

import mage.game.Game;
import mage.game.GameFingerprint;
import mage.game.GameImpl;
import mage.players.DecisionLog;
import mage.players.RecordingPlayer;
import mage.util.ObjectIds;
import mage.util.RandomUtil;
import org.junit.Assert;
import org.mage.test.player.TestPlayer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Determinism gate for the whole test suite: plays every test game three times from the same starting state and
 * the same scripted decisions (the test's own game, then two copies of it taken right before start), and compares
 * the game fingerprint at every priority, plus where each id and random draw came from.
 * <p>
 * Results, in target/determinism-report.txt:
 * <ul>
 * <li>SAME: all three runs agree;</li>
 * <li>NONDET: the two copies disagree, so the game is not deterministic at all (hash order, time, threads...);</li>
 * <li>COPY: the copies agree with each other but not with the original game: copying the game changed how it
 * plays (usually shared objects in the original that the copy splits, or lazily made objects the copy drops).
 * Replays and rollbacks always start from copies, so this matters too;</li>
 * <li>SKIP: not checked (scripted rollbacks).</li>
 * </ul>
 * Off by default. Enable with the system property {@code xmage.determinismCheck}:
 * {@code report} appends results to the report, {@code fail} also fails diverging tests.
 * Example: {@code mvn test -pl Mage.Tests -am -DargLine="-Dfile.encoding=UTF-8 -Dxmage.determinismCheck=report"}
 * <p>
 * AI-side randomness (RandomUtil) is reseeded the same for all runs: this checks the engine, not the AI,
 * whose decisions a real replay feeds back from a log.
 */
public final class TwinGameCheck {

    public static final String PROPERTY = "xmage.determinismCheck";
    // "-Dxmage.determinismCheck.fullStacks=true": record whole creation stacks (slow, for digging into one test)
    private static final boolean FULL_STACKS = Boolean.getBoolean(PROPERTY + ".fullStacks");
    private static final Path REPORT = Paths.get("target", "determinism-report.txt");
    // ids made by AI deliberation (not by a rules action the AI started): a replay doesn't run the AI, so it
    // wouldn't make them, and every later id would differ
    private static final Path AI_IDS_REPORT = Paths.get("target", "determinism-ai-ids.txt");
    private static final int MAX_DIFF_LINES = 12;

    /**
     * What one run did.
     */
    private static final class Run {
        final List<String> states = new ArrayList<>(); // fingerprint at each priority, then at the end
        final List<String> ids = new ArrayList<>(); // creation stack of each id
        final List<String> randoms = new ArrayList<>(); // stack of each random draw
        final java.util.Map<String, String> suspendedIds = new java.util.HashMap<>(); // id prefix -> creation stack
        int aiIds; // see AI_IDS_REPORT
        String firstAiId;
        String error;

        void startTracing(Game game) {
            ((GameImpl) game).setPriorityTracer(g -> states.add(fingerprint(g)));
            game.getState().getIdGenerator().setTracer(n -> {
                ids.add(creationStack());
                if (isMadeByAiDeliberation()) {
                    aiIds++;
                    if (firstAiId == null) {
                        firstAiId = ids.get(ids.size() - 1);
                    }
                }
            });
            game.getState().getRandom().setTracer(() -> randoms.add(creationStack()));
            // random ids made inside decisions: harmless unless one ends up in the game state
            ObjectIds.setSuspendedTracer(id -> suspendedIds.putIfAbsent(id.toString().substring(0, 8), creationStack()));
        }

        void stopTracing(Game game) {
            ((GameImpl) game).setPriorityTracer(null);
            game.getState().getIdGenerator().setTracer(null);
            game.getState().getRandom().setTracer(null);
            ObjectIds.setSuspendedTracer(null);
            states.add(fingerprint(game));
        }
    }

    private final Game copy1;
    private final Game copy2;
    private final long aiSeed;
    private final Run main = new Run();

    private TwinGameCheck(Game copy1, Game copy2, long aiSeed) {
        this.copy1 = copy1;
        this.copy2 = copy2;
        this.aiSeed = aiSeed;
    }

    /**
     * Call right before the game starts. Returns null when the check is off or the game is resumed.
     */
    public static TwinGameCheck prepare(Game game) {
        String mode = System.getProperty(PROPERTY);
        if (mode == null || mode.isEmpty() || game.isPaused() || !(game instanceof GameImpl)) {
            return null;
        }
        boolean scriptedRollback = game.getPlayers().values().stream()
                .map(RecordingPlayer::unwrap).filter(TestPlayer.class::isInstance)
                .flatMap(player -> ((TestPlayer) RecordingPlayer.unwrap(player)).getActions().stream())
                .anyMatch(action -> action.getAction().startsWith("playerAction:Rollback")
                        || action.getAction().startsWith("playerAction:TimelineSeek"));
        if (scriptedRollback || game.getOptions().timelineEnabled) {
            // a timeline game records its own decisions (and may seek)
            // after a rollback the test framework adds the next script to the main game's players only
            return new TwinGameCheck(null, null, 0);
        }
        // some copy constructors make new ids: give both copies the same ones, without using up the game's
        Game copy1;
        Game copy2;
        try (ObjectIds.Scope ignored = ObjectIds.use(game.getState().getIdGenerator().copy())) {
            copy1 = game.copy();
        }
        try (ObjectIds.Scope ignored = ObjectIds.use(game.getState().getIdGenerator().copy())) {
            copy2 = game.copy();
        }
        TwinGameCheck check = new TwinGameCheck(copy1, copy2, RandomUtil.newGameSeed());
        if (RecordingPlayer.isEnabled()) {
            // the main game records its decisions, the second copy replays them instead of playing itself
            game.setDecisionLog(DecisionLog.record());
        }
        check.main.startTracing(game);
        RandomUtil.setSeed(check.aiSeed);
        return check;
    }

    /**
     * Call right after the main game stopped: plays the copies and compares.
     */
    public void runTwinAndCompare(Game mainGame, UUID startingPlayerId, String testName) {
        if (copy1 == null) {
            report("SKIP", testName, "(scripted rollback)");
            return;
        }
        main.stopTracing(mainGame);
        if (main.aiIds > 0) {
            append(AI_IDS_REPORT, main.aiIds + " " + testName + " | " + main.firstAiId);
        }
        Run run1 = play(copy1, startingPlayerId);
        DecisionLog recorded = mainGame.getDecisionLog();
        mainGame.setDecisionLog(null);
        if (recorded != null) {
            copy2.setDecisionLog(DecisionLog.replay(recorded));
        }
        Run run2 = play(copy2, startingPlayerId);

        String status;
        String details;
        if (recorded == null) {
            details = describe(run1, run2, "copy1", "copy2");
            if (details != null) {
                status = "NONDET";
            } else {
                details = describe(main, run1, "main", "copy");
                status = details == null ? "SAME" : "COPY";
            }
        } else {
            // copy2 replayed the main game's decisions: compare it with the main game
            details = describe(main, run1, "main", "copy");
            status = details == null ? "SAME" : "COPY";
            String replay = describe(main, run2, "main", "replay");
            DecisionLog replayed = copy2.getDecisionLog();
            if (replay == null && !replayed.isReplayComplete()) {
                replay = "replay used " + replayed.getPosition() + " of " + recorded.getEntries().size() + " log entries";
            }
            // custom test code ran inside a decision: a replay can't run it again, so a difference is expected
            status += replay == null ? " REPLAY_OK" : recorded.hasUnscripted() ? " REPLAY_UNSUPPORTED" : " REPLAY_DIFF";
            if (replay != null) {
                details = (details == null ? "" : details + "\n") + "replay (" + recorded.getEntries().size()
                        + " log entries, stopped at " + replayed.getPosition() + "): " + replay;
                List<DecisionLog.Entry> entries = recorded.getEntries();
                for (int i = Math.max(0, replayed.getPosition() - 20); i < Math.min(entries.size(), replayed.getPosition() + 6); i++) {
                    details += "\n  " + (i == replayed.getPosition() ? "> " : "  ") + i + " " + entries.get(i);
                }
            }
        }
        report(status, testName, details == null ? "(" + main.states.size() + " states)" : "\n" + details);
        if (details != null && "fail".equals(System.getProperty(PROPERTY))) {
            Assert.fail("Game is not deterministic (" + status + "): " + testName + "\n" + details);
        }
    }

    private Run play(Game game, UUID startingPlayerId) {
        Run run = new Run();
        run.startTracing(game);
        // test players keep a static counter of pre-game priorities, used up by the previous run
        game.getPlayers().values().stream()
                .map(RecordingPlayer::unwrap).filter(TestPlayer.class::isInstance)
                .findFirst()
                .ifPresent(player -> ((TestPlayer) RecordingPlayer.unwrap(player)).setInitialTurns(0));
        RandomUtil.setSeed(aiSeed);
        try {
            game.start(startingPlayerId);
        } catch (Throwable e) {
            run.error = e.toString();
        }
        run.stopTracing(game);
        return run;
    }

    /**
     * @return null if both runs are the same, else where they first went apart
     */
    private static String describe(Run a, Run b, String nameA, String nameB) {
        String result = compareStates(a, b, nameA, nameB);
        if (result == null) {
            return null;
        }
        String randomDifference = firstDifference("random draw", a.randoms, b.randoms, nameA, nameB);
        if (randomDifference != null) {
            result += "\n" + randomDifference;
        }
        String idDifference = firstDifference("id", a.ids, b.ids, nameA, nameB);
        if (idDifference != null) {
            result += "\n" + idDifference;
        }
        // ids in the difference that were made while ids were suspended (inside a player's decision)
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\b[0-9a-f]{8}\\b").matcher(result);
        java.util.Set<String> shown = new java.util.HashSet<>();
        StringBuilder suspended = new StringBuilder();
        while (m.find()) {
            String prefix = m.group();
            String stack = a.suspendedIds.containsKey(prefix) ? a.suspendedIds.get(prefix) : b.suspendedIds.get(prefix);
            if (stack != null && shown.add(prefix) && shown.size() <= 3) {
                suspended.append("\nsuspended id ").append(prefix).append(": ").append(stack);
            }
        }
        return result + suspended;
    }

    // player methods that carry out a decision: ids below them belong to the rules, even when the AI called them
    private static final List<String> RULES_ACTIONS = java.util.Arrays.asList(
            "activateAbility", "cast", "playLand", "playManaAbility", "specialAction",
            "declareAttacker", "declareBlocker", "triggerAbility"
    );

    /**
     * True when the current id is being made by AI code itself (thinking, scoring, checking options), not by a
     * rules action the AI carried out.
     */
    private static boolean isMadeByAiDeliberation() {
        for (StackTraceElement frame : new Throwable().getStackTrace()) {
            String className = frame.getClassName();
            if ((className.startsWith("mage.players.") && RULES_ACTIONS.contains(frame.getMethodName()))
                    || (className.startsWith("mage.target.") && frame.getMethodName().equals("addTarget"))) {
                return false;
            }
            if (className.startsWith("mage.player.ai.") || className.startsWith("org.mage.test.player.TestComputerPlayer")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Where an id was made or a random number drawn: the first frames outside the machinery, with nested
     * constructors and copies folded.
     */
    private static String creationStack() {
        StackTraceElement[] stack = new Throwable().getStackTrace();
        List<String> frames = new ArrayList<>();
        int skippedCopies = 0;
        for (StackTraceElement frame : stack) {
            String className = frame.getClassName();
            if (className.startsWith("mage.util.IdGenerator") || className.startsWith("mage.util.ObjectIds")
                    || className.startsWith(TwinGameCheck.class.getName()) || className.contains("$$Lambda")) {
                continue;
            }
            // nested constructors and copies say little: keep the first few, then show only the real callers
            String method = frame.getMethodName();
            if (!FULL_STACKS && frames.size() >= 3 && (method.equals("<init>") || method.equals("copy"))) {
                skippedCopies++;
                continue;
            }
            if (skippedCopies > 0) {
                frames.add("(" + skippedCopies + " init/copy)");
                skippedCopies = 0;
            }
            frames.add(className.substring(className.lastIndexOf('.') + 1) + "." + method + ":" + frame.getLineNumber());
            // stop at the game's entry: callers above it (test framework, harness) differ between the runs
            boolean gameEntry = className.equals(GameImpl.class.getName())
                    && (method.equals("start") || method.equals("resume"));
            if (gameEntry || (!FULL_STACKS && frames.size() >= 20)) {
                break;
            }
        }
        return String.join(" < ", frames);
    }

    /**
     * The engine part of a creation stack: up to the first frame of the player that decided (a scripted test player
     * in the original, the replaying wrapper in a replay), which differ even when the engine made the same id.
     */
    private static String engineFrames(String stack) {
        int cut = stack.length();
        for (String player : new String[]{" < TestPlayer.", " < RecordingPlayer.", " < TestComputerPlayer"}) {
            int at = stack.indexOf(player);
            if (at >= 0 && at < cut) {
                cut = at;
            }
        }
        // a test's own code (runCode lambdas) calling the engine
        java.util.regex.Matcher testCode = java.util.regex.Pattern.compile(" < \\w+Test\\.lambda\\$").matcher(stack);
        if (testCode.find() && testCode.start() < cut) {
            cut = testCode.start();
        }
        return stack.substring(0, cut);
    }

    /**
     * First id or random draw made differently by the two runs (or made by only one of them). Compares the engine
     * part of the creation stacks.
     */
    static String firstDifference(String what, List<String> a, List<String> b, String nameA, String nameB) {
        int common = Math.min(a.size(), b.size());
        for (int i = 0; i < common; i++) {
            if (!engineFrames(a.get(i)).equals(engineFrames(b.get(i)))) {
                return "first " + what + " made differently, #" + i + ":\n  " + nameA + ": " + a.get(i) + "\n  " + nameB + ": " + b.get(i);
            }
        }
        if (a.size() != b.size()) {
            boolean aLonger = a.size() > b.size();
            return what + "s " + a.size() + " vs " + b.size() + ", first extra " + what + " #" + common
                    + " (" + (aLonger ? nameA : nameB) + "): " + (aLonger ? a : b).get(common);
        }
        return null;
    }

    private static String fingerprint(Game game) {
        // reading the state must not create objects with the game's ids
        try (ObjectIds.Scope ignored = ObjectIds.suspend()) {
            return GameFingerprint.of(game);
        }
    }

    /**
     * @return null if both runs went through the same states, else a description of the first difference
     */
    private static String compareStates(Run a, Run b, String nameA, String nameB) {
        String errors = (a.error == null ? "" : " (" + nameA + " error: " + a.error + ")")
                + (b.error == null ? "" : " (" + nameB + " error: " + b.error + ")");
        int points = Math.min(a.states.size(), b.states.size());
        for (int i = 0; i < points; i++) {
            if (!a.states.get(i).equals(b.states.get(i))) {
                return "first difference at priority " + (i + 1) + " of " + a.states.size() + "/" + b.states.size() + errors
                        + "\n" + diff(a.states.get(i), b.states.get(i), nameA, nameB);
            }
        }
        if (a.states.size() != b.states.size()) {
            return "same states, but different length: " + a.states.size() + " vs " + b.states.size() + errors;
        }
        // an error in only one run is a difference; the same error in both is the test's business
        boolean sameErrors = a.error == null ? b.error == null : a.error.equals(b.error);
        return sameErrors ? null : "same states, but different errors:" + errors;
    }

    private static String diff(String a, String b, String nameA, String nameB) {
        String[] linesA = a.split("\n");
        String[] linesB = b.split("\n");
        List<String> res = new ArrayList<>();
        int max = Math.max(linesA.length, linesB.length);
        for (int i = 0; i < max && res.size() < MAX_DIFF_LINES; i++) {
            String lineA = i < linesA.length ? linesA[i] : "<none>";
            String lineB = i < linesB.length ? linesB[i] : "<none>";
            if (!lineA.equals(lineB)) {
                res.add("  " + nameA + ": " + lineA);
                res.add("  " + nameB + ": " + lineB);
            }
        }
        return String.join("\n", res);
    }

    private static void report(String status, String testName, String details) {
        append(REPORT, status + " " + testName + " " + details);
    }

    private static synchronized void append(Path file, String text) {
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, Collections.singletonList(text.trim()), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new IllegalStateException("Can't write determinism report " + file.toAbsolutePath(), e);
        }
    }
}
