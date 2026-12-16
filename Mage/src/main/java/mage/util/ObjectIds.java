package mage.util;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * New object ids for rules code: use {@link #newId()} instead of {@code UUID.randomUUID()}.
 * <p>
 * While a game executes its rules it installs its own {@link IdGenerator} on the game thread
 * ({@link #use(IdGenerator)}), so every card, ability, effect, token or event created by the rules
 * gets a deterministic id. Outside of that (deck loading, server threads, AI simulation threads) ids stay random.
 * <p>
 * Work on the game thread that is not part of the rules (client views, playable checks for the UI,
 * AI thinking) must run inside {@link #suspend()}: it would otherwise consume ids while recording a game
 * but not while replaying it, and every later id would differ.
 */
public final class ObjectIds {

    private static final ThreadLocal<IdGenerator> CURRENT = new ThreadLocal<>();

    private ObjectIds() {
    }

    /**
     * Scope of an installed or suspended generator; closing it brings back the previous one (scopes nest).
     */
    @FunctionalInterface
    public interface Scope extends AutoCloseable {
        @Override
        void close();
    }

    public static UUID newId() {
        IdGenerator generator = CURRENT.get();
        return generator == null ? UUID.randomUUID() : generator.next();
    }

    /**
     * Stable id for a constant shared by all games: the same in every JVM, and it consumes no game ids.
     */
    public static UUID staticId(String name) {
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Create an object shared by all games, such as a singleton ability, from a static initializer.
     * <p>
     * A class is initialized in whichever game happens to use it first, so ids made there must not come from
     * that game's sequence (a replay in a JVM that already loaded the class would not consume them).
     * Ids made by the factory instead come from a generator seeded by the class name: the same in every JVM.
     */
    public static <T> T createStatic(Class<T> type, Supplier<T> factory) {
        return createStatic(type.getName(), factory);
    }

    /**
     * Same as {@link #createStatic(Class, Supplier)} for a static field: the name must be unique, such as
     * "OwnerClass.fieldName", so two fields of one class don't get the same ids.
     */
    public static <T> T createStatic(String name, Supplier<T> factory) {
        long seed = staticId(name).getMostSignificantBits();
        try (Scope ignored = use(new IdGenerator(seed))) {
            return factory.get();
        }
    }

    /**
     * Create an object that code makes again on every query (such as an ability added on the fly by getAbilities):
     * its ids come from a generator seeded by the owner's id and the purpose, so every call gives the same ids,
     * whether rules code, the UI or the AI asked, and no ids of the game are used up by asking.
     */
    public static <T> T createDerived(UUID ownerId, String purpose, Supplier<T> factory) {
        long seed = staticId(ownerId + ":" + purpose).getMostSignificantBits();
        try (Scope ignored = use(new IdGenerator(seed))) {
            return factory.get();
        }
    }

    /**
     * Generate ids from the given generator on this thread until the scope is closed.
     */
    public static Scope use(IdGenerator generator) {
        IdGenerator previous = CURRENT.get();
        set(generator);
        return () -> set(previous);
    }

    /**
     * Random ids on this thread until the scope is closed, for non-rules work on the game thread.
     */
    public static Scope suspend() {
        return use(null);
    }

    /**
     * True when ids are currently deterministic on this thread.
     */
    public static boolean isActive() {
        return CURRENT.get() != null;
    }

    private static void set(IdGenerator generator) {
        if (generator == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(generator);
        }
    }
}
