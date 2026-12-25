package mage.game.timeline;

import mage.players.DecisionLog;

import java.io.Serializable;
import java.util.*;

/**
 * A game's whole timeline as plain data, to keep it outside the game (a saved game, see TimelineRecordJson) and load
 * it into a new game that starts the same way (GameImpl.loadTimeline): the game's seeds, its players in order, every
 * branch with its recorded decisions and points, and where the game was.
 * <p>
 * Loading replays the recorded decisions from the start of the game, so the new game must start in the same state:
 * the same seeds, the same players in the same order, the same cards with the same ids.
 */
public final class TimelineRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * One branch: its own decisions and points, from where it forked off its parent (before that, it shares the
     * parent's).
     */
    public static final class Branch implements Serializable {

        private static final long serialVersionUID = 1L;

        private final int id;
        private final int parentId;
        private final int forkPoint;
        private final int forkEntry;
        private final List<DecisionLog.Entry> entries;
        private final List<TimelinePoint> points;

        /**
         * @param parentId  -1 for the first branch
         * @param forkPoint index of the branch's first own point (see TimelineBranch.getForkPoint)
         * @param forkEntry index in the parent's line where the branch's own entries begin: entries before it are
         *                  the parent's
         * @param entries   the branch's own entries, from forkEntry on
         * @param points    the branch's own points, from forkPoint on
         */
        public Branch(int id, int parentId, int forkPoint, int forkEntry, List<DecisionLog.Entry> entries, List<TimelinePoint> points) {
            this.id = id;
            this.parentId = parentId;
            this.forkPoint = forkPoint;
            this.forkEntry = forkEntry;
            this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
            this.points = Collections.unmodifiableList(new ArrayList<>(points));
        }

        public int getId() {
            return id;
        }

        public int getParentId() {
            return parentId;
        }

        public int getForkPoint() {
            return forkPoint;
        }

        public int getForkEntry() {
            return forkEntry;
        }

        public List<DecisionLog.Entry> getEntries() {
            return entries;
        }

        public List<TimelinePoint> getPoints() {
            return points;
        }
    }

    private final long randomSeed;
    private final long idSeed;
    private final List<UUID> players;
    private final Set<UUID> humans;
    private final UUID choosingPlayerId;
    private final List<Branch> branches;
    private final TimelinePosition position;

    /**
     * @param randomSeed the game's start seed for random draws (Game.getRandomSeed)
     * @param idSeed     the seed of the game's object ids (GameState.getIdGenerator)
     * @param players          the game's players, in the game's order
     * @param humans           the players a person played when the game started (the log has the changes, see
     *                         DecisionLog.Kind.PLAYED_BY); who plays the loaded game doesn't matter
     * @param choosingPlayerId the player the game was told chooses who starts (Game.start), null when the game
     *                         picked one itself (the first game of a match)
     * @param branches         parents before their children, the first branch first
     * @param position         where the game was
     */
    public TimelineRecord(long randomSeed, long idSeed, List<UUID> players, Set<UUID> humans, UUID choosingPlayerId,
                          List<Branch> branches, TimelinePosition position) {
        this.randomSeed = randomSeed;
        this.idSeed = idSeed;
        this.players = Collections.unmodifiableList(new ArrayList<>(players));
        this.humans = Collections.unmodifiableSet(new LinkedHashSet<>(humans));
        this.choosingPlayerId = choosingPlayerId;
        this.branches = Collections.unmodifiableList(new ArrayList<>(branches));
        this.position = position;
    }

    public long getRandomSeed() {
        return randomSeed;
    }

    public long getIdSeed() {
        return idSeed;
    }

    public List<UUID> getPlayers() {
        return players;
    }

    public Set<UUID> getHumans() {
        return humans;
    }

    public UUID getChoosingPlayerId() {
        return choosingPlayerId;
    }

    public List<Branch> getBranches() {
        return branches;
    }

    public TimelinePosition getPosition() {
        return position;
    }

    /**
     * The same record at another position (a saved game loaded at another point of its timeline).
     */
    public TimelineRecord at(TimelinePosition position) {
        return new TimelineRecord(randomSeed, idSeed, players, humans, choosingPlayerId, branches, position);
    }

    /**
     * The same record for a game whose players have other ids: the n-th of newPlayers takes the place of the n-th
     * recorded player, in every decision and point.
     */
    public TimelineRecord withPlayers(List<UUID> newPlayers) {
        if (newPlayers.size() != players.size()) {
            throw new IllegalArgumentException("the record has " + players.size() + " players, not " + newPlayers.size());
        }
        Map<UUID, UUID> map = new HashMap<>();
        for (int i = 0; i < players.size(); i++) {
            map.put(players.get(i), newPlayers.get(i));
        }
        List<Branch> mapped = new ArrayList<>();
        for (Branch branch : branches) {
            List<DecisionLog.Entry> entries = new ArrayList<>();
            for (DecisionLog.Entry entry : branch.entries) {
                List<Serializable> values = new ArrayList<>();
                for (Serializable value : entry.getValues()) {
                    values.add(remap(value, map));
                }
                entries.add(DecisionLog.Entry.of(entry.getKind(), (UUID) remap(entry.getPlayerId(), map), entry.getName(), values));
            }
            List<TimelinePoint> points = new ArrayList<>();
            for (TimelinePoint point : branch.points) {
                points.add(new TimelinePoint(point.getIndex(), point.getEntryIndex(), point.getTurn(), point.getStep(),
                        (UUID) remap(point.getActivePlayerId(), map), (UUID) remap(point.getPlayerId(), map),
                        point.getDecision(), point.getLog(), point.getLogAfter()));
            }
            mapped.add(new Branch(branch.id, branch.parentId, branch.forkPoint, branch.forkEntry, entries, points));
        }
        Set<UUID> newHumans = new LinkedHashSet<>();
        humans.forEach(id -> newHumans.add(map.get(id)));
        return new TimelineRecord(randomSeed, idSeed, newPlayers, newHumans, (UUID) remap(choosingPlayerId, map), mapped, position);
    }

    private static Serializable remap(Serializable value, Map<UUID, UUID> map) {
        if (value instanceof UUID) {
            return map.getOrDefault(value, (UUID) value);
        }
        if (value instanceof List) {
            ArrayList<Serializable> list = new ArrayList<>();
            for (Object item : (List<?>) value) {
                list.add(remap((Serializable) item, map));
            }
            return list;
        }
        if (value instanceof Object[]) {
            Object[] array = (Object[]) value;
            Serializable[] copy = new Serializable[array.length];
            for (int i = 0; i < array.length; i++) {
                copy[i] = remap((Serializable) array[i], map);
            }
            return copy;
        }
        return value;
    }
}
