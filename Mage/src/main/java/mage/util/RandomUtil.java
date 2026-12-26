package mage.util;

import java.awt.*;
import java.util.Collection;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * JVM-wide random source for code outside of games (boosters, drafts, deck building, UI) and for AI decisions.
 * <p>
 * Rules code inside a game must use {@link mage.game.Game#getRandom()} instead, see {@link GameRandom}.
 * <p>
 * Work that must give the same result again, such as opening the packs of a seeded event, runs with a source of its
 * own on its thread, see {@link #use(Random)}.
 * <p>
 * Created by IGOUDT on 5-9-2016.
 */
public final class RandomUtil {

    private static final Random random = new Random(); // thread safe with seed support
    private static final ThreadLocal<Random> CURRENT = new ThreadLocal<>(); // see use

    private RandomUtil() {
    }

    /**
     * Take all random numbers on this thread from the given source until the scope is closed (scopes nest). Other
     * threads don't notice.
     */
    public static ObjectIds.Scope use(Random source) {
        Random previous = CURRENT.get();
        set(source);
        return () -> set(previous);
    }

    private static void set(Random source) {
        if (source == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(source);
        }
    }

    /**
     * Start seed for a new game's {@link GameRandom}: the only place where a game's randomness comes from here.
     */
    public static long newGameSeed() {
        return getRandom().nextLong();
    }

    public static Random getRandom() {
        Random source = CURRENT.get();
        return source == null ? random : source;
    }

    public static int nextInt() {
        return getRandom().nextInt();
    }

    public static int nextInt(int max) {
        return getRandom().nextInt(max);
    }

    public static boolean nextBoolean() {
        return getRandom().nextBoolean();
    }

    public static double nextDouble() {
        return getRandom().nextDouble();
    }

    public static Color nextColor() {
        return new Color(RandomUtil.nextInt(256), RandomUtil.nextInt(256), RandomUtil.nextInt(256));
    }

    /**
     * Seed the source of the whole JVM.
     */
    public static void setSeed(long newSeed) {
        random.setSeed(newSeed);
    }

    public static <T> T randomFromCollection(Collection<T> collection) {
        if (collection.size() < 2) {
            return collection.stream().findFirst().orElse(null);
        }
        int rand = nextInt(collection.size());
        int count = 0;
        for (T current : collection) {
            if (count == rand) {
                return current;
            }
            count++;
        }
        return null;
    }
}
