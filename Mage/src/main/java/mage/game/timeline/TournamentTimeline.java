package mage.game.timeline;

import mage.cards.Card;
import mage.cards.decks.DeckCardLists;
import mage.util.GameRandom;
import mage.util.IdGenerator;
import mage.util.ObjectIds;
import mage.util.RandomUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * History of a tournament up to its game, see Timeline: every pick of the draft, then the decks. Each point is what the
 * whole table decided there.
 * <p>
 * How: all packs are opened at the start, so what everybody has in front of them follows from the packs and the points
 * before. Nothing is replayed to go somewhere: the position changes at once, and the tournament's thread, which waits for
 * the players' decisions, notices it (getChanges), drops what was not decided completely, and goes on from there.
 * <p>
 * All randomness comes from one seed, see use.
 */
public final class TournamentTimeline extends Timeline<TournamentPoint, TimelineBranch<TournamentPoint>> {

    private final long seed;
    private List<List<List<Card>>> boosters; // by round and seat, null until opened
    private int pickCount;
    private boolean limited;
    private int changes; // see getChanges
    private int seeks; // see getSeeks
    private boolean seeking;

    public TournamentTimeline(long seed) {
        this.seed = seed;
        current = addBranch(new TimelineBranch<>(newBranchId(), null, 0));
        current.setAnnounced(); // the first branch exists from the start
    }

    // the start

    public long getSeed() {
        return seed;
    }

    /**
     * A seed for one purpose, which follows from the tournament's: what one of them is used for never shifts another.
     */
    public long getSeed(String purpose) {
        GameRandom random = new GameRandom(seed);
        random.setSeed(random.nextLong() ^ purpose.hashCode());
        return random.nextLong();
    }

    /**
     * Until the scope is closed, random numbers (RandomUtil) and new object ids on this thread follow from the seed for
     * this purpose: the same cards again, with the same ids.
     */
    public ObjectIds.Scope use(String purpose) {
        ObjectIds.Scope random = RandomUtil.use(new GameRandom(getSeed(purpose)));
        ObjectIds.Scope ids = ObjectIds.use(new IdGenerator(getSeed(purpose + " ids")));
        return () -> {
            ids.close();
            random.close();
        };
    }

    /**
     * Tells what there is to decide, before the first decision.
     *
     * @param boosters  the packs, by round and seat
     * @param pickCount number of picks in the draft, 0 without one: then the packs are the players' own
     * @param limited   whether the players build decks here
     */
    public synchronized void open(List<List<List<Card>>> boosters, int pickCount, boolean limited) {
        if (isOpen()) {
            throw new IllegalStateException("the packs are open already");
        }
        this.boosters = boosters;
        this.pickCount = pickCount;
        this.limited = limited;
    }

    /**
     * Instead of open: goes on with a saved tournament, see SavedTournamentJson.
     *
     * @param saved its branches, a parent before its children
     */
    synchronized void load(List<List<List<Card>>> boosters, int pickCount, boolean limited,
                           List<TimelineBranch<TournamentPoint>> saved, TimelinePosition position) {
        open(boosters, pickCount, limited);
        branches.clear();
        saved.forEach(this::addBranch);
        TimelinePosition target = checkSeek(position);
        current = branches.get(target.getBranch());
        headPoint = target.getPoint();
    }

    public synchronized boolean isOpen() {
        return boosters != null;
    }

    // reading

    /**
     * What is decided where it is.
     */
    public synchronized TournamentPoint.Kind getStep() {
        if (headPoint < pickCount) {
            return TournamentPoint.Kind.PICK;
        }
        return limited && headPoint == pickCount ? TournamentPoint.Kind.DECKS : TournamentPoint.Kind.GAME;
    }

    public synchronized List<List<List<Card>>> getBoosters() {
        return boosters;
    }

    /**
     * Number of picks in the draft, 0 without one.
     */
    public synchronized int getPickCount() {
        return pickCount;
    }

    synchronized boolean isLimited() {
        return limited;
    }

    /**
     * The cards a player took in the draft up to here.
     */
    public synchronized List<Card> getPicks(int seat) {
        List<Card> picks = new ArrayList<>();
        for (int i = 0; i < Math.min(headPoint, pickCount); i++) {
            picks.add(current.getPoint(i).getPicks().get(seat));
        }
        return picks;
    }

    /**
     * The cards a player can build a deck from: their picks, or all cards from their own packs.
     */
    public synchronized List<Card> getPool(int seat) {
        if (pickCount > 0) {
            return getPicks(seat);
        }
        List<Card> pool = new ArrayList<>();
        for (List<List<Card>> round : boosters) {
            pool.addAll(round.get(seat));
        }
        return pool;
    }

    /**
     * The decks built before the game it is at, by seat; none before that.
     */
    public synchronized List<DeckCardLists> getDecks() {
        return limited && headPoint > pickCount ? current.getPoint(pickCount).getDecks() : Collections.emptyList();
    }

    @Override
    public synchronized boolean isSeeking() {
        return seeking;
    }

    @Override
    public synchronized int getFirstSeekablePoint() {
        return isOpen() ? 0 : -1;
    }

    // deciding

    /**
     * Counts the holds, releases and seeks: a decision the table began before one of them doesn't count any more, see
     * record.
     */
    public synchronized int getChanges() {
        return changes;
    }

    @Override
    void changed() {
        changes++;
        super.changed();
    }

    /**
     * From any thread: what waitForChange waits for (isOver) may have come.
     */
    public synchronized void wake() {
        notifyAll();
    }

    /**
     * Tournament's thread: waits until something changed since then, or until it is over.
     */
    public synchronized void waitForChange(int since, BooleanSupplier isOver) {
        while (changes == since && !isOver.getAsBoolean()) {
            try {
                wait(HOLD_CHECK_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    /**
     * Tournament's thread: the table decided, and it goes on after that. A decision that was made here before goes on
     * along the branch that has it; another one after going back starts a branch.
     *
     * @param since the changes (getChanges) when the table began to decide
     * @return false if something changed since: then it was not recorded, and the table is somewhere else, or held
     */
    public boolean record(int since, TournamentPoint point) {
        synchronized (this) {
            if (changes != since) {
                return false;
            }
            int index = headPoint;
            TimelineBranch<TournamentPoint> decided = findDecided(branch ->
                    index < branch.getPointCount() && branch.getPoint(index).isSameDecision(point));
            if (decided == null && index < current.getPointCount()) {
                current = addBranch(new TimelineBranch<>(newBranchId(), current, index));
                current.setAnnounced();
                happened(new TimelineEvent<>(TimelineEvent.Kind.BRANCH_ADDED, current, null, null));
            }
            headPoint++;
            if (decided == null) {
                current.addPoint(point);
                happened(new TimelineEvent<>(TimelineEvent.Kind.POINT_ADDED, current, point, getPosition()));
            } else {
                current = decided;
                happened(new TimelineEvent<>(TimelineEvent.Kind.MOVED, current, null, getPosition()));
            }
        }
        tellAll();
        return true;
    }

    // going somewhere

    /**
     * Counts the seeks: the players have other cards after one, and may be back in after losing.
     */
    public synchronized int getSeeks() {
        return seeks;
    }

    /**
     * Goes to a position, from any thread. The tournament's thread then deals what is there and calls arrived.
     *
     * @return the position it goes to (a point the branch shares with its parent is moved to the parent)
     * @throws IllegalArgumentException if there is no such position
     */
    public TimelinePosition seek(TimelinePosition position) {
        TimelinePosition target;
        synchronized (this) {
            target = checkSeek(position);
            if (target.equals(getPosition())) {
                return target;
            }
            current = branches.get(target.getBranch());
            headPoint = target.getPoint();
            seeks++;
            seeking = true;
            happened(new TimelineEvent<>(TimelineEvent.Kind.SEEK_STARTED, null, null, target));
            changed();
        }
        tell();
        return target;
    }

    /**
     * Tournament's thread: the players have what is there.
     *
     * @param since the changes (getChanges) before it was dealt
     */
    public void arrived(int since) {
        synchronized (this) {
            if (!seeking || changes != since) {
                return;
            }
            seeking = false;
            happened(new TimelineEvent<>(TimelineEvent.Kind.SEEK_DONE, null, null, getPosition()));
        }
        tellAll();
    }
}
