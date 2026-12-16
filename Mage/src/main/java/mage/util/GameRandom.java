package mage.util;

import java.util.Collection;
import java.util.Iterator;
import java.util.Random;

/**
 * Seeded random source owned by a single game (see {@link mage.game.Game#getRandom()}).
 * <p>
 * All rules-level randomness (shuffles, coin flips, die rolls, "at random" choices) must come from here,
 * never from {@link RandomUtil}: the generator lives in {@link mage.game.GameState}, so it is copied with
 * game copies/simulations and restored with rollbacks. Given the same seed and the same player decisions,
 * a game then plays out identically, which is the base of deterministic replay.
 * <p>
 * AI decision making must NOT draw from the real game's generator (use {@link RandomUtil} instead):
 * a replay feeds recorded decisions back without running the AI, so AI draws would shift the sequence.
 * AI simulations on game copies are fine: each copy owns its own generator.
 * <p>
 * Implementation: SplitMix64 behind the {@link Random} API, so the whole state is one long
 * (cheap to copy, stable across JVM versions) and existing {@code Random}-based code keeps working.
 */
public final class GameRandom extends Random implements Copyable<GameRandom> {

    private static final long serialVersionUID = 1L;

    private static final long GOLDEN_GAMMA = 0x9E3779B97F4A7C15L;

    // no field initializer: Random's constructor calls setSeed before subclass fields are initialized
    private long state;
    private transient Runnable tracer;

    public GameRandom(long seed) {
        super(seed);
    }

    private GameRandom(GameRandom source) {
        super(0);
        this.state = source.state;
    }

    @Override
    public GameRandom copy() {
        return new GameRandom(this);
    }

    /**
     * Current position of the generator, for determinism checks: two runs of the same game must agree on it.
     */
    public long getPosition() {
        return state;
    }

    /**
     * Continue from the position of another generator (state restore): this instance and its tracer stay.
     */
    public void setPosition(GameRandom source) {
        this.state = source.state;
    }

    @Override
    public synchronized void setSeed(long seed) {
        this.state = seed;
    }

    /**
     * Observer of every draw, for determinism checks: find out which code drew. Not copied.
     */
    public void setTracer(Runnable tracer) {
        this.tracer = tracer;
    }

    private long nextLong64() {
        if (tracer != null) {
            tracer.run();
        }
        long z = (state += GOLDEN_GAMMA);
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    @Override
    protected int next(int bits) {
        return (int) (nextLong64() >>> (64 - bits));
    }

    @Override
    public long nextLong() {
        return nextLong64();
    }

    /**
     * Polar method without Random's cached second value: that cache is private to Random,
     * so it would be lost on copy and break determinism.
     */
    @Override
    public double nextGaussian() {
        double v1, v2, s;
        do {
            v1 = 2 * nextDouble() - 1;
            v2 = 2 * nextDouble() - 1;
            s = v1 * v1 + v2 * v2;
        } while (s >= 1 || s == 0);
        return v1 * StrictMath.sqrt(-2 * StrictMath.log(s) / s);
    }

    /**
     * Random element of a collection. The collection's iteration order must itself be deterministic
     * (lists, linked sets/maps), otherwise the pick still varies between runs.
     *
     * @return null for an empty collection
     */
    public <T> T randomFromCollection(Collection<T> collection) {
        if (collection.isEmpty()) {
            return null;
        }
        if (collection.size() == 1) {
            return collection.iterator().next();
        }
        int index = nextInt(collection.size());
        Iterator<T> it = collection.iterator();
        for (int i = 0; i < index; i++) {
            it.next();
        }
        return it.next();
    }
}
