package mage.game.timeline;

import mage.constants.PhaseStep;
import mage.game.Game;
import mage.players.DecisionLog;
import mage.players.Player;
import org.apache.log4j.Logger;

import java.util.*;

/**
 * History of a game, see Timeline.
 * <p>
 * How: games are deterministic (seeded randomness and ids, see mage.util.GameRandom and mage.util.ObjectIds), so a
 * game is its starting state plus its players' decisions (DecisionLog). The timeline keeps a checkpoint of the game
 * at turn starts. A seek restores the closest checkpoint before the target, replays the recorded decisions up to the
 * target without showing them, then hands the decisions back to the players.
 * <p>
 * Threads: seeks are requested from any thread (requestSeek), and run on the game thread, which unwinds the way a
 * turn rollback does (Game.executingRollback) and then calls executeSeek. A player can hold the game (hold): the game
 * thread waits before each decision until released, so the game stays where seeks take it. Readers on other threads use inspect, or
 * the synchronized getters.
 */
public final class GameTimeline extends Timeline<TimelinePoint, GameBranch> implements DecisionLog.Listener {

    private static final Logger logger = Logger.getLogger(GameTimeline.class);

    public static final int DEFAULT_MAX_CHECKPOINTS = 40;

    /**
     * Most game log lines a point keeps while its decision is made, and after it (see TimelinePoint.getLog).
     */
    public static final int MAX_LOG_LINES = 20;

    /**
     * Saves and restores the game's data at a checkpoint (the game's state, and what the game keeps outside it).
     */
    public interface CheckpointStore {
        /**
         * Game thread, at a turn start: a copy of everything needed to go back here.
         */
        Object save();

        /**
         * Game thread, during a seek: puts the game back where save was called. The data must stay reusable.
         */
        void restore(Object data);
    }

    private static final class Checkpoint {
        final List<DecisionLog.Entry> line; // the line it was made on: valid for lines sharing its first entryIndex entries
        final int entryIndex;
        final int turn;
        final Object data;

        Checkpoint(List<DecisionLog.Entry> line, int entryIndex, int turn, Object data) {
            this.line = line;
            this.entryIndex = entryIndex;
            this.turn = turn;
            this.data = data;
        }
    }

    // the top-level decision being made, until it is recorded completely
    private static final class OpenPoint {
        final int entryIndex;
        final int turn;
        final PhaseStep step;
        final UUID activePlayerId;
        final UUID playerId;
        final String decision;
        final List<String> log = new ArrayList<>();

        OpenPoint(int entryIndex, int turn, PhaseStep step, UUID activePlayerId, UUID playerId, String decision) {
            this.entryIndex = entryIndex;
            this.turn = turn;
            this.step = step;
            this.activePlayerId = activePlayerId;
            this.playerId = playerId;
            this.decision = decision;
        }
    }

    private final Game game;
    private final CheckpointStore store;
    private final int maxCheckpoints;
    private final List<Checkpoint> checkpoints = new ArrayList<>();
    private DecisionLog log;
    private TimelinePosition pendingSeek; // requested, the game thread is unwinding
    private TimelinePosition seekTarget; // the game thread is replaying toward it
    private Checkpoint replayFrom; // the checkpoint that replay started from
    private OpenPoint open;
    private GameBranch lastBranch; // the last point made, until the next decision begins: it takes the log after it
    private TimelinePoint lastPoint;
    private final List<String> logAfter = new ArrayList<>();
    private UUID choosingPlayerId; // see TimelineRecord.getChoosingPlayerId
    private final Set<UUID> humans = new HashSet<>(); // see TimelineRecord.getHumans

    public GameTimeline(Game game, CheckpointStore store, int maxCheckpoints) {
        this.game = game;
        this.store = store;
        this.maxCheckpoints = Math.max(2, maxCheckpoints);
    }

    /**
     * Starts recording, before the game's first decision: returns the log the game must use (Game.setDecisionLog).
     */
    public synchronized DecisionLog start() {
        return start(null);
    }

    /**
     * Same as start(), for a game told who chooses the starting player (Game.start): a loaded record starts the same.
     */
    public synchronized DecisionLog start(UUID choosingPlayerId) {
        if (log != null) {
            throw new IllegalStateException("timeline already started");
        }
        this.choosingPlayerId = choosingPlayerId;
        game.getPlayers().values().stream().filter(Player::isHuman).map(Player::getId).forEach(humans::add);
        log = DecisionLog.record();
        log.setListener(this);
        current = newBranch(null, 0, log.line());
        current.setAnnounced(); // the first branch exists from the start
        headPoint = 0;
        return log;
    }

    /**
     * Starts with a saved timeline instead of recording a new one (see start): the game, which must start the way
     * the saved one did, replays the decisions of the record's branch up to its position without showing them (as a
     * seek does), then the players decide. Returns the log the game must use.
     *
     * @throws IllegalArgumentException if the record does not hold together
     */
    public synchronized DecisionLog load(TimelineRecord record) {
        if (log != null) {
            throw new IllegalStateException("timeline already started");
        }
        choosingPlayerId = record.getChoosingPlayerId();
        humans.addAll(record.getHumans());
        game.getPlayers().values().forEach(player -> player.setHuman(humans.contains(player.getId())));
        for (TimelineRecord.Branch saved : record.getBranches()) {
            GameBranch parent = null;
            if (saved.getParentId() >= 0) {
                parent = branches.get(saved.getParentId());
                if (parent == null) {
                    throw new IllegalArgumentException("branch " + saved.getId() + " comes before its parent " + saved.getParentId());
                }
            } else if (!branches.isEmpty() || saved.getForkEntry() != 0 || saved.getForkPoint() != 0) {
                throw new IllegalArgumentException("branch " + saved.getId() + " has no parent");
            }
            if (branches.containsKey(saved.getId())) {
                throw new IllegalArgumentException("two branches " + saved.getId());
            }
            List<DecisionLog.Entry> line = new ArrayList<>();
            if (parent != null) {
                if (saved.getForkEntry() > parent.getLine().size() || saved.getForkPoint() > parent.getPointCount()) {
                    throw new IllegalArgumentException("branch " + saved.getId() + " forks after the end of its parent");
                }
                // the same entries as the parent's (see sharesPrefix)
                line.addAll(parent.getLine().subList(0, saved.getForkEntry()));
            }
            line.addAll(saved.getEntries());
            GameBranch branch = new GameBranch(saved.getId(), parent, saved.getForkPoint(), line);
            for (TimelinePoint point : saved.getPoints()) {
                if (point.getIndex() != branch.getPointCount() || point.getEntryIndex() < 0 || point.getEntryIndex() >= line.size()) {
                    throw new IllegalArgumentException("branch " + saved.getId() + " has a misplaced point " + point.getIndex());
                }
                branch.addPoint(point);
            }
            branch.setAnnounced();
            addBranch(branch);
        }
        TimelinePosition position = record.getPosition();
        GameBranch branch = position == null ? null : branches.get(position.getBranch());
        if (branch == null || position.getPoint() < 0 || position.getPoint() > branch.getPointCount()) {
            throw new IllegalArgumentException("the record has no position " + position);
        }
        TimelinePosition target = canonical(branch, position.getPoint());
        current = branches.get(target.getBranch());
        headPoint = target.getPoint();
        int liveFrom = headPoint < current.getPointCount() ? current.getPoint(headPoint).getEntryIndex() : current.getLine().size();
        // a seek from the start of the game, which has no checkpoint (see replayFailed)
        seekTarget = target;
        replayFrom = null;
        log = DecisionLog.replayUntil(current.getLine(), 0, liveFrom, this);
        return log;
    }

    /**
     * The whole timeline as plain data, to save it (see TimelineRecord): every branch, and where the game is. A
     * decision being made is left out: loading the record asks for it again.
     *
     * @throws IllegalStateException if the timeline is not recording yet, or the game is going to another point
     */
    public synchronized TimelineRecord record() {
        if (log == null) {
            throw new IllegalStateException("timeline not started");
        }
        if (isSeeking()) {
            throw new IllegalStateException("the game is going to another point of its timeline");
        }
        List<TimelineRecord.Branch> saved = new ArrayList<>();
        for (GameBranch branch : getBranches()) {
            List<DecisionLog.Entry> line = branch.getLine();
            int end = line.size();
            if (open != null && line == log.line()) {
                end = Math.min(end, open.entryIndex);
            }
            List<TimelinePoint> points = new ArrayList<>(branch.getPoints());
            if (branch == lastBranch && lastPoint != null && !logAfter.isEmpty()) {
                // what the game logged after its last decision so far
                points.set(points.size() - 1, lastPoint.withLogAfter(logAfter));
            }
            int forkEntry = branch.getParent() == null || points.isEmpty() ? 0 : points.get(0).getEntryIndex();
            saved.add(new TimelineRecord.Branch(branch.getId(), branch.getParentId(), branch.getForkPoint(), forkEntry,
                    line.subList(forkEntry, end), points));
        }
        return new TimelineRecord(game.getRandomSeed(), game.getState().getIdGenerator().getSeed(),
                new ArrayList<>(game.getState().getPlayers().keySet()), humans, choosingPlayerId, saved, getPosition());
    }

    // reading

    /**
     * Where the game is now (or will be, during a seek: see isSeeking).
     */
    @Override
    public synchronized TimelinePosition getPosition() {
        if (pendingSeek != null) {
            return pendingSeek;
        }
        if (seekTarget != null) {
            return seekTarget;
        }
        return super.getPosition();
    }

    @Override
    public synchronized boolean isSeeking() {
        return pendingSeek != null || seekTarget != null;
    }

    public synchronized boolean hasPendingSeek() {
        return pendingSeek != null;
    }

    /**
     * Earliest point a seek can go to: decisions before the first turn (mulligans) come before the first
     * checkpoint. -1 until the first turn starts.
     */
    @Override
    public synchronized int getFirstSeekablePoint() {
        if (checkpoints.isEmpty()) {
            return -1;
        }
        int firstEntry = checkpoints.get(0).entryIndex;
        GameBranch root = branches.get(0);
        int point = 0;
        while (point < root.getPointCount() && root.getPoint(point).getEntryIndex() < firstEntry) {
            point++;
        }
        return point;
    }

    /**
     * Whether the first turn started: only then the game can go back.
     */
    public synchronized boolean hasCheckpoint() {
        return !checkpoints.isEmpty();
    }

    public synchronized int getCheckpointCount() {
        return checkpoints.size();
    }

    // seeking

    /**
     * Asks the game to go to a position, from any thread: checks it, stops recording, and returns the position the
     * game is going to (a point the branch shares with its parent is moved to the parent). The caller makes waiting
     * players stop (see Game.seekTimeline); the game thread then unwinds and calls executeSeek.
     *
     * @throws IllegalArgumentException if there is no such position, or it is before the first turn
     * @throws IllegalStateException    if the timeline is not recording yet
     */
    public TimelinePosition requestSeek(TimelinePosition position) {
        TimelinePosition target;
        synchronized (this) {
            target = checkSeek(position);
            completeLastPoint();
            pendingSeek = target;
            log.freeze();
            notifyAll(); // a decision held (see hold) goes on, for the game to unwind
            happened(new TimelineEvent<>(TimelineEvent.Kind.SEEK_STARTED, null, null, target));
        }
        tell();
        return target;
    }

    /**
     * @throws IllegalStateException if the timeline is not recording yet
     */
    @Override
    public synchronized TimelinePosition checkSeek(TimelinePosition position) {
        if (log == null) {
            throw new IllegalStateException("timeline not started");
        }
        return super.checkSeek(position); // not before the first turn, see getFirstSeekablePoint
    }

    /**
     * Game thread, once it unwound (see hasPendingSeek): restores the closest checkpoint before the target and sets
     * up the replay up to it. The game then plays the turn again from its start.
     */
    public void executeSeek() {
        Checkpoint checkpoint;
        synchronized (this) {
            TimelinePosition target = pendingSeek;
            if (target == null) {
                return;
            }
            pendingSeek = null;
            log.discardOpenDecision();
            open = null;
            completeLastPoint(); // done by requestSeek: nothing is logged since
            if (!current.isAnnounced()) {
                // forked for a decision that wasn't finished: nothing of it is left
                branches.remove(current.getId());
                current = branches.get(current.getParentId());
            }
            GameBranch branch = branches.get(target.getBranch());
            List<DecisionLog.Entry> line = branch.getLine();
            int liveFrom = target.getPoint() < branch.getPointCount()
                    ? branch.getPoint(target.getPoint()).getEntryIndex()
                    : line.size();
            checkpoint = closestCheckpoint(line, liveFrom);
            if (checkpoint == null) {
                throw new IllegalStateException("no checkpoint before " + target); // checked by requestSeek
            }
            current = branch;
            headPoint = target.getPoint();
            seekTarget = target;
            replayFrom = checkpoint;
            log = DecisionLog.replayUntil(line, checkpoint.entryIndex, liveFrom, this);
        }
        store.restore(checkpoint.data);
        game.setDecisionLog(log);
    }

    // holding the game

    // game thread, before a decision: waits while the game is held (until a seek comes, or the game ends)
    private synchronized boolean isHeldHere() {
        return getHeldBy() != null && pendingSeek == null && !game.hasEnded();
    }

    private synchronized void waitWhileHeld() {
        while (isHeldHere()) {
            try {
                wait(HOLD_CHECK_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    // after the game's end

    /**
     * Game thread, once the game ended: the last decision gets what the game logged after it, and a seek to there is
     * done (it has no next decision to stop at). One that ended before its target goes where replayFailed says.
     */
    public void gameEnded() {
        completeLastPoint();
        tellAll();
        if (pendingSeek == null && !log.goLiveHere()) {
            TimelinePosition fallback = replayFailed();
            if (fallback != null) {
                requestSeek(fallback);
            }
        }
    }

    /**
     * Game thread, after the game's end: waits a moment for a seek. Returns whether one was asked for.
     */
    public synchronized boolean waitForSeek() {
        if (pendingSeek == null) {
            try {
                wait(HOLD_CHECK_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return pendingSeek != null;
    }

    // the game log

    /**
     * Game thread: a line of the game log (Game.informPlayers). It goes to the decision being made, or else to the last
     * one made (see TimelinePoint.getLog, getLogAfter); the log of a replay is not kept.
     */
    public synchronized void logged(String message) {
        if (log == null || log.isFrozen() || seekTarget != null || message == null || message.isEmpty()) {
            return;
        }
        if (open != null) {
            if (open.log.size() < MAX_LOG_LINES) {
                open.log.add(message);
            }
        } else if (lastPoint != null && logAfter.size() < MAX_LOG_LINES) {
            logAfter.add(message);
        }
    }

    // the next decision begins (or a seek): the last point made gets the log after it, if there was any
    private synchronized void completeLastPoint() {
        if (lastPoint != null && !logAfter.isEmpty()) {
            TimelinePoint point = lastPoint.withLogAfter(logAfter);
            lastBranch.replacePoint(point.getIndex(), point);
            happened(new TimelineEvent<>(TimelineEvent.Kind.POINT_COMPLETED, lastBranch, point, null));
        }
        lastBranch = null;
        lastPoint = null;
        logAfter.clear();
    }

    /**
     * Game thread: the replay of a seek went another way than the recorded game did (DecisionLog's
     * ReplayMismatchException), so it can't reach its target. Returns where the game can go instead: where the replay
     * started (its checkpoint, a turn start, so nothing is replayed), along the same branch. Null when not replaying,
     * or when the replay failed there already.
     */
    public synchronized TimelinePosition replayFailed() {
        if (seekTarget == null) {
            return null;
        }
        // a loaded timeline (see load) replays from the start of the game, which has no checkpoint: it stops at the
        // last turn start its replay reached (for a game saved by another XMage version, where it still went the same)
        Checkpoint from = replayFrom != null ? replayFrom : closestCheckpoint(current.getLine(), log.getPosition());
        if (from == null) {
            return null;
        }
        int point = 0;
        while (point < current.getPointCount() && current.getPoint(point).getEntryIndex() < from.entryIndex) {
            point++;
        }
        if (point >= seekTarget.getPoint()) {
            return null;
        }
        logger.warn("timeline: the replay to " + seekTarget + " failed, going to " + point + " (turn " + from.turn + " start) instead");
        return new TimelinePosition(current.getId(), point);
    }

    // checkpoints

    /**
     * Game thread, at the start of every turn: keeps a checkpoint here, unless there is one already.
     */
    public void turnStarted(int turn) {
        List<DecisionLog.Entry> line;
        int index;
        synchronized (this) {
            if (log == null || log.isFrozen()) {
                return;
            }
            line = log.line();
            index = log.currentIndex();
            Checkpoint closest = closestCheckpoint(line, index);
            if (closest != null && closest.entryIndex == index) {
                return;
            }
        }
        Object data = store.save();
        synchronized (this) {
            checkpoints.add(new Checkpoint(line, index, turn, data));
            thinCheckpoints();
        }
    }

    private Checkpoint closestCheckpoint(List<DecisionLog.Entry> line, int index) {
        Checkpoint best = null;
        for (Checkpoint checkpoint : checkpoints) {
            if (checkpoint.entryIndex <= index && (best == null || checkpoint.entryIndex > best.entryIndex)
                    && sharesPrefix(checkpoint.line, line, checkpoint.entryIndex)) {
                best = checkpoint;
            }
        }
        return best;
    }

    // lines of branches share their entries (the same objects) up to where they fork
    private static boolean sharesPrefix(List<DecisionLog.Entry> a, List<DecisionLog.Entry> b, int length) {
        if (a == b) {
            return a.size() >= length;
        }
        if (a.size() < length || b.size() < length) {
            return false;
        }
        for (int i = 0; i < length; i++) {
            if (a.get(i) != b.get(i)) {
                return false;
            }
        }
        return true;
    }

    // drops the checkpoint closest to the one before it (never the first): seeks replay a little longer there
    private void thinCheckpoints() {
        while (checkpoints.size() > maxCheckpoints) {
            int drop = -1;
            int smallestGap = Integer.MAX_VALUE;
            for (int i = 1; i < checkpoints.size(); i++) {
                Checkpoint checkpoint = checkpoints.get(i);
                int previous = -1;
                for (Checkpoint other : checkpoints) {
                    if (other != checkpoint && other.entryIndex < checkpoint.entryIndex && other.entryIndex > previous
                            && sharesPrefix(other.line, checkpoint.line, other.entryIndex)) {
                        previous = other.entryIndex;
                    }
                }
                int gap = previous < 0 ? Integer.MAX_VALUE : checkpoint.entryIndex - previous;
                if (gap < smallestGap) {
                    smallestGap = gap;
                    drop = i;
                }
            }
            if (drop < 0) {
                return;
            }
            checkpoints.remove(drop);
        }
    }

    // DecisionLog.Listener, game thread

    @Override
    public void wentLive(DecisionLog decisionLog) {
        synchronized (this) {
            if (seekTarget == null) {
                return;
            }
            headPoint = seekTarget.getPoint();
            seekTarget = null;
            replayFrom = null;
            happened(new TimelineEvent<>(TimelineEvent.Kind.SEEK_DONE, null, null, new TimelinePosition(current.getId(), headPoint)));
        }
        tellAll();
    }

    @Override
    public List<DecisionLog.Entry> followedLine(DecisionLog decisionLog, int position, List<DecisionLog.Entry> decision) {
        List<DecisionLog.Entry> line;
        synchronized (this) {
            GameBranch found = findDecided(branch -> DecisionLog.sameDecision(branch.getLine(), position, decision));
            if (found == null) {
                return null; // a new branch: forked, then afterTopLevelDecision
            }
            open = null;
            current = found;
            // the decision recorded here has its log; what the game logs until the next one is the same again
            headPoint++;
            line = found.getLine();
            happened(new TimelineEvent<>(TimelineEvent.Kind.MOVED, current, null, new TimelinePosition(current.getId(), headPoint)));
        }
        tellAll();
        return line;
    }

    @Override
    public synchronized void forked(DecisionLog decisionLog) {
        // announced with its first point, see afterTopLevelDecision
        current = newBranch(current, headPoint, decisionLog.line());
    }

    @Override
    public void beforeTopLevelDecision(DecisionLog decisionLog, int entryIndex, UUID playerId, String method) {
        completeLastPoint();
        tellAll();
        // players see the game where it waits: it asks nothing (the decision comes after), so nothing else shows it
        if (isHeldHere()) {
            game.fireUpdatePlayersEvent();
        }
        waitWhileHeld();
        synchronized (this) {
            open = new OpenPoint(entryIndex, game.getTurnNum(), game.getTurnStepType(), game.getActivePlayerId(), playerId, method);
        }
    }

    @Override
    public void afterTopLevelDecision(DecisionLog decisionLog, int entryIndex) {
        synchronized (this) {
            if (open == null || open.entryIndex != entryIndex) {
                return;
            }
            TimelinePoint point = new TimelinePoint(current.getPointCount(), entryIndex, open.turn, open.step,
                    open.activePlayerId, open.playerId, open.decision, open.log,
                    Collections.emptyList());
            open = null;
            if (!current.isAnnounced()) {
                current.setAnnounced();
                happened(new TimelineEvent<>(TimelineEvent.Kind.BRANCH_ADDED, current, null, null));
            }
            current.addPoint(point);
            lastBranch = current;
            lastPoint = point;
            headPoint = current.getPointCount();
            happened(new TimelineEvent<>(TimelineEvent.Kind.POINT_ADDED, current, point,
                    new TimelinePosition(current.getId(), headPoint)));
        }
        tellAll();
    }

    private GameBranch newBranch(GameBranch parent, int forkPoint, List<DecisionLog.Entry> line) {
        return addBranch(new GameBranch(newBranchId(), parent, forkPoint, line));
    }
}
