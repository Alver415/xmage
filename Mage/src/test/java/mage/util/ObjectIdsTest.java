package mage.util;

import mage.abilities.keyword.FlyingAbility;
import org.junit.Assert;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class ObjectIdsTest {

    private static List<UUID> next(IdGenerator generator, int count) {
        List<UUID> res = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            res.add(generator.next());
        }
        return res;
    }

    @Test
    public void test_Generator_SameSeedSameIds() {
        Assert.assertEquals(next(new IdGenerator(5), 100), next(new IdGenerator(5), 100));
        Assert.assertNotEquals(next(new IdGenerator(5), 100), next(new IdGenerator(6), 100));
    }

    @Test
    public void test_Generator_UniqueAndWellFormed() {
        IdGenerator generator = new IdGenerator(123);
        Set<UUID> ids = new HashSet<>();
        Set<Integer> hashes = new HashSet<>();
        for (int i = 0; i < 200_000; i++) {
            UUID id = generator.next();
            Assert.assertEquals(4, id.version());
            Assert.assertEquals(2, id.variant());
            Assert.assertTrue("duplicated id", ids.add(id));
            hashes.add(id.hashCode());
        }
        Assert.assertEquals(200_000, generator.getCount());
        // ids are used as hash keys everywhere: hash codes must spread like random UUIDs
        Assert.assertTrue("bad hash spread: " + hashes.size(), hashes.size() > 199_000);
    }

    @Test
    public void test_Generator_CopyContinuesIndependently() {
        IdGenerator original = new IdGenerator(9);
        next(original, 10);
        IdGenerator copy = original.copy();
        Assert.assertEquals(next(original.copy(), 5), next(copy, 5));
        Assert.assertEquals(10, original.getCount());
        Assert.assertEquals(15, copy.getCount());
        Assert.assertEquals(9, copy.getSeed());
    }

    @Test
    public void test_Scopes_UseSuspendAndNest() {
        Assert.assertFalse(ObjectIds.isActive());
        IdGenerator game = new IdGenerator(1);
        UUID expectedFirst = new IdGenerator(1).next();

        try (ObjectIds.Scope ignored = ObjectIds.use(game)) {
            Assert.assertTrue(ObjectIds.isActive());
            Assert.assertEquals(expectedFirst, ObjectIds.newId());

            try (ObjectIds.Scope ignored2 = ObjectIds.suspend()) {
                Assert.assertFalse(ObjectIds.isActive());
                ObjectIds.newId();
                Assert.assertEquals("suspended ids must not consume the game's sequence", 1, game.getCount());
            }

            Assert.assertTrue("closing a nested scope must bring back the outer one", ObjectIds.isActive());
            ObjectIds.newId();
            Assert.assertEquals(2, game.getCount());
        }
        Assert.assertFalse(ObjectIds.isActive());
    }

    @Test
    public void test_Scopes_ClosedOnException() {
        IdGenerator game = new IdGenerator(1);
        try (ObjectIds.Scope ignored = ObjectIds.use(game)) {
            throw new IllegalStateException("test");
        } catch (IllegalStateException e) {
            // expected
        }
        Assert.assertFalse("a failing scope must not leave the thread with a generator", ObjectIds.isActive());
    }

    @Test
    public void test_Static_SameInEveryJvmAndConsumesNoGameIds() {
        IdGenerator game = new IdGenerator(1);
        try (ObjectIds.Scope ignored = ObjectIds.use(game)) {
            Object first = ObjectIds.createStatic(Object.class, () -> ObjectIds.newId());
            Object second = ObjectIds.createStatic(Object.class, () -> ObjectIds.newId());
            Assert.assertEquals("static ids depend on the class only", first, second);
            Assert.assertEquals("static objects must not consume the game's ids", 0, game.getCount());
            Assert.assertTrue("the game's generator must be back after creation", ObjectIds.isActive());
        }

        // singleton abilities: first id of the class-named generator, whatever thread or game loaded the class
        UUID expected = new IdGenerator(ObjectIds.staticId(FlyingAbility.class.getName()).getMostSignificantBits()).next();
        Assert.assertEquals(expected, FlyingAbility.getInstance().getId());
    }

    @Test
    public void test_Derived_SameOnEveryCallAndConsumesNoGameIds() {
        UUID owner = UUID.randomUUID();
        IdGenerator game = new IdGenerator(7);
        try (ObjectIds.Scope ignored = ObjectIds.use(game)) {
            UUID first = ObjectIds.createDerived(owner, "flashback", ObjectIds::newId);
            UUID again = ObjectIds.createDerived(owner, "flashback", ObjectIds::newId);
            Assert.assertEquals("same owner and purpose, same ids", first, again);
            Assert.assertNotEquals("other purpose, other ids", first, ObjectIds.createDerived(owner, "other", ObjectIds::newId));
            Assert.assertEquals("game ids untouched", 0, game.getCount());
            ObjectIds.newId();
            Assert.assertEquals("game generator active again after the call", 1, game.getCount());
        }
        // also outside a game (UI, AI threads): still the same ids
        Assert.assertEquals(ObjectIds.createDerived(owner, "flashback", ObjectIds::newId),
                ObjectIds.createDerived(owner, "flashback", ObjectIds::newId));
    }
}
