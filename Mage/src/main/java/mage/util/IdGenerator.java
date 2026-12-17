package mage.util;

import java.io.Serializable;
import java.util.UUID;
import java.util.function.LongConsumer;

/**
 * Deterministic source of object ids for one game, see {@link ObjectIds}.
 * <p>
 * The n-th id of a generator depends only on its seed and n, so a game replayed from the same seed with the
 * same decisions creates the same objects under the same ids (and hash-based collections iterate them in
 * the same order). Ids look like random version 4 UUIDs, so hash distribution and id-based logic are unchanged.
 * <p>
 * Lives in {@link mage.game.GameState}: game copies get their own generator at the same position.
 */
public final class IdGenerator implements Serializable, Copyable<IdGenerator> {

    private static final long serialVersionUID = 1L;

    private static final long GOLDEN_GAMMA = 0x9E3779B97F4A7C15L;

    private final long seed;
    private long count;
    private transient LongConsumer tracer; // determinism checks only: told about every new id, not copied

    public IdGenerator(long seed) {
        this.seed = seed;
        this.count = 0;
    }

    private IdGenerator(IdGenerator source) {
        this.seed = source.seed;
        this.count = source.count;
    }

    @Override
    public IdGenerator copy() {
        return new IdGenerator(this);
    }

    public long getSeed() {
        return seed;
    }

    /**
     * Number of ids generated so far: two runs of the same game must agree on it at every point.
     */
    public long getCount() {
        return count;
    }

    /**
     * Goes back to where another generator of the same game was (a timeline seek restores a checkpoint, then replays
     * from it: the replay must make the same ids again). In place: the game thread keeps using this object.
     */
    public void setPosition(IdGenerator source) {
        if (source.seed != seed) {
            throw new IllegalArgumentException("id generator of another game");
        }
        this.count = source.count;
    }

    /**
     * Observer of every new id (its index), for determinism checks: find out which code made an id.
     */
    public void setTracer(LongConsumer tracer) {
        this.tracer = tracer;
    }

    public UUID next() {
        long n = count++;
        if (tracer != null) {
            tracer.accept(n);
        }
        // SplitMix64 finalizer is a bijection: distinct n give distinct high bits for the same seed
        long high = mix(seed + n * GOLDEN_GAMMA);
        long low = mix(high ^ seed ^ GOLDEN_GAMMA);
        high = (high & ~0xF000L) | 0x4000L; // version 4
        low = (low & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L; // IETF variant
        return new UUID(high, low);
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
