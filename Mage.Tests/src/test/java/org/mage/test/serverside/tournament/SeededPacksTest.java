package org.mage.test.serverside.tournament;

import mage.cards.Card;
import mage.cards.ExpansionSet;
import mage.cards.Sets;
import mage.cards.decks.Deck;
import mage.cards.repository.CardScanner;
import mage.game.draft.DraftCube;
import mage.game.draft.ReshuffledSet;
import mage.game.jumpstart.JumpstartPoolGenerator;
import mage.tournament.cubes.CubeFromDeck;
import mage.util.GameRandom;
import mage.util.IdGenerator;
import mage.util.ObjectIds;
import mage.util.RandomUtil;
import org.junit.Assert;
import org.junit.BeforeClass;
import org.junit.Test;
import org.mage.test.serverside.base.MageTestPlayerBase;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Packs opened with a random source of their own (RandomUtil.use) follow from its seed alone: the same seed gives the
 * same cards with the same ids, whatever other threads of the server draw meanwhile. Checked for all that can open a
 * pack: every set with boosters, every cube, and the drafts that mix sets.
 */
public class SeededPacksTest extends MageTestPlayerBase {

    private static final int PACKS = 6; // some sets and cubes draw from what the packs before left

    // the cubes of the draft plugin, relative to Mage.Tests
    private static final Path CUBES = Paths.get("../Mage.Server.Plugins/Mage.Tournament.BoosterDraft/src/mage/tournament/cubes");

    @BeforeClass
    public static void scanCards() {
        CardScanner.scan();
    }

    private static List<String> seeded(long seed, Supplier<? extends Collection<Card>> pack) {
        List<String> cards = new ArrayList<>();
        try (ObjectIds.Scope ignored = RandomUtil.use(new GameRandom(seed));
             ObjectIds.Scope ignoredToo = ObjectIds.use(new IdGenerator(seed))) {
            for (int i = 0; i < PACKS; i++) {
                for (Card card : pack.get()) {
                    cards.add(card.getExpansionSetCode() + ' ' + card.getCardNumber() + ' ' + card.getName() + ' ' + card.getId());
                }
            }
        }
        return cards;
    }

    /**
     * @param source makes what opens the packs anew, as each event does
     */
    private static void check(String name, Supplier<Supplier<? extends Collection<Card>>> source, List<String> errors) {
        List<String> first = seeded(1, source.get());
        List<String> same = seeded(1, source.get());
        List<String> other = seeded(2, source.get());
        if (first.isEmpty()) {
            errors.add(name + ": no cards");
        } else if (!first.equals(same)) {
            int at = 0;
            while (at < Math.min(first.size(), same.size()) && first.get(at).equals(same.get(at))) {
                at++;
            }
            errors.add(name + ": other packs from the same seed, from card " + at + " of " + first.size() + " on");
        } else if (first.equals(other)) {
            errors.add(name + ": the same packs from another seed");
        }
    }

    private static List<ExpansionSet> setsWithBoosters() {
        return Sets.getInstance().values().stream()
                .filter(ExpansionSet::hasBoosters)
                .sorted(Comparator.comparing(ExpansionSet::getCode))
                .collect(Collectors.toList());
    }

    private static List<Constructor<?>> cubes() throws IOException {
        List<Constructor<?>> cubes = new ArrayList<>();
        try (Stream<Path> files = Files.list(CUBES)) {
            for (Path file : files.sorted().collect(Collectors.toList())) {
                String name = file.getFileName().toString().replace(".java", "");
                try {
                    Class<?> cube = Class.forName("mage.tournament.cubes." + name);
                    if (cube != CubeFromDeck.class) { // empty without its deck, see test_CubeFromDeck
                        cubes.add(cube.getConstructor());
                    }
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        return cubes;
    }

    private static DraftCube newCube(Constructor<?> constructor) {
        try {
            return (DraftCube) constructor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void assertNone(List<String> errors) {
        Assert.assertTrue(String.join("\n", errors), errors.isEmpty());
    }

    @Test
    public void test_EverySet() {
        List<String> errors = new ArrayList<>();
        List<ExpansionSet> sets = setsWithBoosters();
        Assert.assertTrue("found " + sets.size() + " sets with boosters", sets.size() > 100);
        for (ExpansionSet set : sets) {
            check(set.getCode() + " - " + set.getName(), () -> set::createBooster, errors);
        }
        assertNone(errors);
    }

    @Test
    public void test_EveryCube() throws IOException {
        List<String> errors = new ArrayList<>();
        List<Constructor<?>> cubes = cubes();
        Assert.assertTrue("found " + cubes.size() + " cubes", cubes.size() > 40);
        for (Constructor<?> cube : cubes) {
            check(cube.getDeclaringClass().getSimpleName(), () -> newCube(cube)::createBooster, errors);
        }
        assertNone(errors);
    }

    @Test
    public void test_CubeFromDeck() {
        Deck deck = new Deck();
        Sets.findSet("DOM").createBooster().forEach(deck.getCards()::add);
        Sets.findSet("M19").createBooster().forEach(deck.getCards()::add);
        List<String> errors = new ArrayList<>();
        check("cube from a deck", () -> new CubeFromDeck(deck)::createBooster, errors);
        assertNone(errors);
    }

    @Test
    public void test_MixedSetsAndJumpstart() {
        List<String> errors = new ArrayList<>();
        List<ExpansionSet> sets = Arrays.asList(Sets.findSet("DOM"), Sets.findSet("M19"), Sets.findSet("GRN"));
        check("reshuffled", () -> new ReshuffledSet(sets, 10, 3, 1)::createBooster, errors);
        check("jumpstart", () -> JumpstartPoolGenerator::generatePool, errors);
        assertNone(errors);
    }

    @Test
    public void test_OtherThreadsDontNotice() throws InterruptedException {
        ExpansionSet set = Sets.findSet("DOM");
        List<String> alone = seeded(1, set::createBooster);

        AtomicBoolean done = new AtomicBoolean();
        Thread other = new Thread(() -> {
            while (!done.get()) {
                RandomUtil.nextInt();
            }
        });
        other.start();
        try {
            Assert.assertEquals("another game draws meanwhile", alone, seeded(1, set::createBooster));
        } finally {
            done.set(true);
            other.join();
        }

        RandomUtil.setSeed(5);
        int next = RandomUtil.nextInt();
        RandomUtil.setSeed(5);
        seeded(1, set::createBooster);
        Assert.assertEquals("the server's source goes on where it was", next, RandomUtil.nextInt());
    }

    @Test
    public void test_ScopesNest() {
        try (ObjectIds.Scope ignored = RandomUtil.use(new GameRandom(1))) {
            int first = RandomUtil.nextInt();
            try (ObjectIds.Scope inner = RandomUtil.use(new GameRandom(1))) {
                Assert.assertEquals(first, RandomUtil.nextInt());
            }
            GameRandom twoIn = new GameRandom(1);
            twoIn.nextInt();
            Assert.assertEquals("the outer source goes on", twoIn.nextInt(), RandomUtil.nextInt());
        }
    }
}
