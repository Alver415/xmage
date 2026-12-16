package mage.util;

import org.junit.Assert;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class GameRandomTest {

    private static List<Long> draw(GameRandom random, int count) {
        List<Long> res = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            res.add(random.nextLong());
            res.add((long) random.nextInt(1000));
            res.add(random.nextBoolean() ? 1L : 0L);
            res.add(Double.doubleToLongBits(random.nextDouble()));
            res.add(Double.doubleToLongBits(random.nextGaussian()));
        }
        return res;
    }

    @Test
    public void test_SameSeedSameSequence() {
        Assert.assertEquals(draw(new GameRandom(123), 50), draw(new GameRandom(123), 50));
        Assert.assertNotEquals(draw(new GameRandom(123), 50), draw(new GameRandom(321), 50));
    }

    @Test
    public void test_KnownValues() {
        // SplitMix64 reference values for seed 0, pins the algorithm: a change would break stored replays
        GameRandom random = new GameRandom(0);
        Assert.assertEquals(0xE220A8397B1DCDAFL, random.nextLong());
        Assert.assertEquals(0x6E789E6AA1B965F4L, random.nextLong());
        Assert.assertEquals(0x06C45D188009454FL, random.nextLong());
    }

    @Test
    public void test_CopyContinuesSameSequenceIndependently() {
        GameRandom original = new GameRandom(42);
        draw(original, 10);

        GameRandom copy = original.copy();
        List<Long> fromCopy = draw(copy, 20);
        List<Long> fromOriginal = draw(original, 20);
        Assert.assertEquals("copy must continue from the same position", fromOriginal, fromCopy);

        // drawing from one must not move the other
        draw(copy, 5);
        Assert.assertEquals(draw(original.copy(), 3), draw(original.copy(), 3));
        Assert.assertNotEquals(draw(original.copy(), 3), draw(copy.copy(), 3));
    }

    @Test
    public void test_SetSeedRestarts() {
        GameRandom random = new GameRandom(7);
        List<Long> first = draw(random, 10);
        random.setSeed(7);
        Assert.assertEquals(first, draw(random, 10));
    }

    @Test
    public void test_SerializationKeepsPosition() throws Exception {
        GameRandom random = new GameRandom(99);
        draw(random, 10);

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(random);
        }
        GameRandom restored;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            restored = (GameRandom) in.readObject();
        }
        Assert.assertEquals(draw(random, 10), draw(restored, 10));
    }

    @Test
    public void test_ShuffleIsSeeded() {
        List<Integer> a = new ArrayList<>(Arrays.asList(1, 2, 3, 4, 5, 6, 7, 8, 9, 10));
        List<Integer> b = new ArrayList<>(a);
        Collections.shuffle(a, new GameRandom(5));
        Collections.shuffle(b, new GameRandom(5));
        Assert.assertEquals(a, b);
    }

    @Test
    public void test_RandomFromCollection() {
        GameRandom random = new GameRandom(1);
        Assert.assertNull(random.randomFromCollection(Collections.emptyList()));
        Assert.assertEquals("x", random.randomFromCollection(Collections.singletonList("x")));

        List<String> items = Arrays.asList("a", "b", "c", "d");
        int index = new GameRandom(3).nextInt(items.size());
        Assert.assertEquals(items.get(index), new GameRandom(3).randomFromCollection(items));
    }

    @Test
    public void test_RoughlyUniform() {
        GameRandom random = new GameRandom(2024);
        int[] buckets = new int[6];
        int rolls = 60000;
        for (int i = 0; i < rolls; i++) {
            buckets[random.nextInt(6)]++;
        }
        for (int count : buckets) {
            Assert.assertTrue("die roll distribution is off: " + Arrays.toString(buckets),
                    Math.abs(count - rolls / 6) < rolls / 60);
        }
    }
}
