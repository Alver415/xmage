package mage.game.timeline;

import org.apache.log4j.Logger;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * History of a game or a tournament as a tree of branches of decisions, to go back to any decision and play on from
 * there (a new branch, the old future kept), or forward again along a branch.
 * <p>
 * Here is what both have: the branches, where it is on them, who holds it, and who is told. How they get to another
 * position differs, see GameTimeline and TournamentTimeline.
 * <p>
 * Threads: one thread plays (the game's, the tournament's); any other can ask to hold or to go somewhere. Readers on
 * other threads use inspect, or the synchronized getters.
 *
 * @param <P> a decision
 * @param <B> a branch of them
 */
public abstract class Timeline<P, B extends TimelineBranch<P>> {

    private static final Logger logger = Logger.getLogger(Timeline.class);

    // how often a waiting thread checks whether it is over meanwhile
    static final long HOLD_CHECK_MILLIS = 500;

    final Map<Integer, B> branches = new LinkedHashMap<>();
    private final List<Consumer<TimelineEvent<P>>> listeners = new CopyOnWriteArrayList<>();
    B current; // branch it is on
    int headPoint; // where it is on the branch: index of the next decision
    private int nextBranchId;
    private UUID heldBy; // the player holding it, see hold
    private final Queue<TimelineEvent<P>> untold = new ArrayDeque<>(); // see happened
    private boolean telling; // a thread tells the listeners

    Timeline() {
    }

    public void addListener(Consumer<TimelineEvent<P>> listener) {
        listeners.add(listener);
    }

    public void removeListener(Consumer<TimelineEvent<P>> listener) {
        listeners.remove(listener);
    }

    /**
     * With the lock held, together with the change itself: so the listeners hear of the changes in the order they were
     * made, whichever threads made them. Call tell after that, without the lock.
     */
    void happened(TimelineEvent<P> event) {
        untold.add(event);
    }

    /**
     * Tells the listeners what happened. If another thread is telling them already, it tells them this too, and this one
     * goes on: a listener can make a change itself, also in another timeline.
     */
    void tell() {
        while (true) {
            TimelineEvent<P> event;
            synchronized (this) {
                if (telling || untold.isEmpty()) {
                    return;
                }
                telling = true;
                event = untold.remove();
            }
            for (Consumer<TimelineEvent<P>> listener : listeners) {
                try {
                    listener.accept(event);
                } catch (RuntimeException e) {
                    logger.error("timeline listener failed on " + event, e);
                }
            }
            synchronized (this) {
                telling = false;
                notifyAll();
            }
        }
    }

    /**
     * The thread that plays, before it goes on: the listeners know everything that happened up to here.
     */
    public void tellAll() {
        tell();
        synchronized (this) {
            while (telling || !untold.isEmpty()) {
                try {
                    wait(HOLD_CHECK_MILLIS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    // reading

    /**
     * Runs a reader with the timeline locked: the branches and their points don't change meanwhile.
     */
    public synchronized <T> T inspect(Function<? super Timeline<P, B>, T> reader) {
        return reader.apply(this);
    }

    /**
     * Branches, in the order they were made (the first branch first). Read with inspect from other threads.
     */
    public synchronized List<B> getBranches() {
        List<B> list = new ArrayList<>();
        for (B branch : branches.values()) {
            if (branch.isAnnounced()) {
                list.add(branch);
            }
        }
        return list;
    }

    public synchronized B getBranch(int id) {
        B branch = branches.get(id);
        return branch != null && branch.isAnnounced() ? branch : null;
    }

    /**
     * Where it is now (or will be, during a seek: see isSeeking).
     */
    public synchronized TimelinePosition getPosition() {
        TimelineBranch<P> branch = current;
        while (!branch.isAnnounced()) {
            // forked for a decision that isn't finished yet: still at the fork point of the branch it came from
            branch = branch.getParent();
        }
        return new TimelinePosition(branch.getId(), headPoint);
    }

    /**
     * Whether it is on its way to another position.
     */
    public abstract boolean isSeeking();

    /**
     * Earliest point a seek can go to, -1 while there is none.
     */
    public abstract int getFirstSeekablePoint();

    /**
     * Checks a seek without asking for it: returns the position it would go to (a point the branch shares with its
     * parent is moved to the parent).
     *
     * @throws IllegalArgumentException if there is no such position, or it is too early (see getFirstSeekablePoint)
     */
    public synchronized TimelinePosition checkSeek(TimelinePosition position) {
        if (position == null) {
            throw new IllegalArgumentException("no position");
        }
        TimelineBranch<P> branch = getBranch(position.getBranch());
        if (branch == null) {
            throw new IllegalArgumentException("no branch " + position.getBranch());
        }
        if (position.getPoint() < 0 || position.getPoint() > branch.getPointCount()) {
            throw new IllegalArgumentException("branch " + branch.getId() + " has points 0 to " + branch.getPointCount());
        }
        int first = getFirstSeekablePoint();
        if (first < 0 || position.getPoint() < first) {
            throw new IllegalArgumentException("can't go back before point " + first);
        }
        return canonical(branch, position.getPoint());
    }

    // a point shared with the parent belongs to the parent (the moment before a branch's first own point too)
    static TimelinePosition canonical(TimelineBranch<?> branch, int point) {
        while (branch.getParent() != null && point <= branch.getForkPoint()) {
            branch = branch.getParent();
        }
        return new TimelinePosition(branch.getId(), point);
    }

    // branches

    int newBranchId() {
        return nextBranchId++;
    }

    B addBranch(B branch) {
        branches.put(branch.getId(), branch);
        nextBranchId = Math.max(nextBranchId, branch.getId() + 1);
        return branch;
    }

    /**
     * The branch where a decision made now is recorded already: the one it is on, or one that forked from it right
     * here. Null for a new decision.
     */
    B findDecided(Function<? super B, Boolean> decidedSame) {
        if (decidedSame.apply(current)) {
            return current;
        }
        for (B branch : branches.values()) {
            if (branch.isAnnounced() && branch.getParent() == current && branch.getForkPoint() == headPoint
                    && decidedSame.apply(branch)) {
                return branch;
            }
        }
        return null;
    }

    // holding

    // it is held or not any more, or goes somewhere else: whoever waits looks again
    void changed() {
        notifyAll();
    }

    /**
     * A player holds it, from any thread: before the next decision everybody waits (AI players too), until release.
     * Seeks still go through: it goes to their position and waits there.
     *
     * @return false if it is held already
     */
    public boolean hold(UUID playerId) {
        synchronized (this) {
            if (heldBy != null) {
                return false;
            }
            heldBy = playerId;
            happened(new TimelineEvent<>(TimelineEvent.Kind.HELD, null, null, null, playerId));
            changed();
        }
        tell();
        return true;
    }

    /**
     * Ends the hold, from any thread: it goes on from where it is.
     *
     * @param playerId who ends it, null for the game or the tournament itself
     */
    public void release(UUID playerId) {
        synchronized (this) {
            if (heldBy == null) {
                return;
            }
            heldBy = null;
            happened(new TimelineEvent<>(TimelineEvent.Kind.RELEASED, null, null, null, playerId));
            changed();
        }
        tell();
    }

    /**
     * The player holding it, or null.
     */
    public synchronized UUID getHeldBy() {
        return heldBy;
    }
}
