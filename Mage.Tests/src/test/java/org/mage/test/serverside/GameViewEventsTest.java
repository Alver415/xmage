package org.mage.test.serverside;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.game.DamageDealt;
import mage.game.CastingCost;
import mage.game.Game;
import mage.game.GameState;
import mage.game.PermanentExit;
import mage.game.StackExit;
import mage.game.events.DamagedPlayerEvent;
import mage.game.stack.Spell;
import mage.game.stack.StackObject;
import mage.view.CardView;
import mage.view.GameView;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.player.TestPlayer;
import org.mage.test.serverside.base.CardTestPlayerBase;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * What a client needs to follow a card and its damage: the whole card behind a spell, and the damage dealt.
 */
public class GameViewEventsTest extends CardTestPlayerBase {

    @Test
    public void test_DamageDealt_SourceTargetAndAmount() {
        // Lightning Bolt deals 3 damage to any target.
        addCard(Zone.HAND, playerA, "Lightning Bolt");
        addCard(Zone.BATTLEFIELD, playerA, "Mountain");
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears"); // 2/2

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        attack(1, playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertLife(playerB, 20 - 3 - 2);
        List<DamageDealt> damage = getGameView(playerB).getDamageDealt();
        Assert.assertEquals(2, damage.size());

        Assert.assertEquals(1, damage.get(0).getNumber());
        Assert.assertEquals(3, damage.get(0).getAmount());
        Assert.assertEquals(playerB.getId(), damage.get(0).getTargetId());
        Assert.assertFalse(damage.get(0).isCombat());

        Assert.assertEquals(2, damage.get(1).getNumber());
        Assert.assertEquals(2, damage.get(1).getAmount());
        Assert.assertEquals(playerB.getId(), damage.get(1).getTargetId());
        Assert.assertEquals(getPermanent("Grizzly Bears", playerA).getId(), damage.get(1).getSourceId());
        Assert.assertTrue(damage.get(1).isCombat());
    }

    @Test
    public void test_DamageDealt_RestoredStateIsIsolated() {
        runCode("damage after a restore must not change the state it was restored from",
                1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> {
                    dealDamage(game, 1);
                    GameState saved = game.getState().copy();
                    GameState restored = game.getState().copy();

                    dealDamage(game, 2);
                    Assert.assertEquals("a copy is isolated", 1, saved.getDamageDealt().size());

                    restored.restore(saved, false);
                    restored.handleEvent(new DamagedPlayerEvent(playerB.getId(), playerA.getId(), playerA.getId(), 3, false), game);
                    Assert.assertEquals(1, saved.getDamageDealt().size());
                    Assert.assertEquals(2, restored.getDamageDealt().size());
                    Assert.assertEquals("numbers go back with the game", 2, restored.getDamageDealt().get(1).getNumber());
                });

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();
    }

    private void dealDamage(Game game, int amount) {
        game.getState().handleEvent(new DamagedPlayerEvent(playerB.getId(), playerA.getId(), playerA.getId(), amount, false), game);
    }

    @Test
    public void test_MainCardId_SpellNamesItsCard() {
        addCard(Zone.HAND, playerA, "Lightning Bolt");
        addCard(Zone.BATTLEFIELD, playerA, "Mountain");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        runCode("both players see which card a spell is", 1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> {
            Spell spell = getSpell(game);
            Assert.assertEquals(spell.getMainCard().getId(), getSpellView(game, playerA).getMainCardId());
            Assert.assertEquals(spell.getMainCard().getId(), getSpellView(game, playerB).getMainCardId());
        });

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();

        assertLife(playerB, 20 - 3);
    }

    @Test
    public void test_MainCardId_FaceDownSpellIsHiddenFromOpponent() {
        // Morph {4}{G}
        addCard(Zone.HAND, playerA, "Pine Walker");
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 3);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Pine Walker using Morph");
        runCode("a face down spell must not tell which card it is", 1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> {
            Assert.assertEquals(getSpell(game).getMainCard().getId(), getSpellView(game, playerA).getMainCardId());
            Assert.assertNull(getSpellView(game, playerB).getMainCardId());
        });

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();
    }

    @Test
    public void test_StackExits_ResolvedCounteredAndFizzled() {
        addCard(Zone.HAND, playerA, "Lightning Bolt", 3);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 3);
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears"); // 2/2
        // Counter target spell.
        addCard(Zone.HAND, playerB, "Counterspell");
        addCard(Zone.BATTLEFIELD, playerB, "Island", 2);

        // both bolts have the same target: the second to resolve has none left
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", "Grizzly Bears");
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", "Grizzly Bears");
        // countered
        castSpell(1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        castSpell(1, PhaseStep.POSTCOMBAT_MAIN, playerB, "Counterspell", "Lightning Bolt", "Lightning Bolt");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertLife(playerB, 20);
        assertGraveyardCount(playerB, "Grizzly Bears", 1);
        List<StackExit> exits = getGameView(playerB).getStackExits();
        Assert.assertEquals(Arrays.asList(
                StackExit.Reason.RESOLVED, StackExit.Reason.FIZZLED,
                StackExit.Reason.COUNTERED, StackExit.Reason.RESOLVED
        ), exits.stream().map(StackExit::getReason).collect(Collectors.toList()));
        Assert.assertEquals(4, exits.get(3).getNumber());
        Assert.assertEquals("each object leaves once", 4, exits.stream().map(StackExit::getObjectId).distinct().count());
    }

    @Test
    public void test_StackExits_AbilityFizzled() {
        // {T}: Prodigal Pyromancer deals 1 damage to any target.
        addCard(Zone.BATTLEFIELD, playerA, "Prodigal Pyromancer", 2);
        addCard(Zone.BATTLEFIELD, playerB, "Memnite"); // 1/1

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{T}: {this} deals", "Memnite");
        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{T}: {this} deals", "Memnite");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();

        assertGraveyardCount(playerB, "Memnite", 1);
        Assert.assertEquals(Arrays.asList(StackExit.Reason.RESOLVED, StackExit.Reason.FIZZLED),
                getGameView(playerA).getStackExits().stream().map(StackExit::getReason).collect(Collectors.toList()));
    }

    @Test
    public void test_PermanentExits_DestroyedAndSacrificed() {
        // {T}, Sacrifice Bottle Gnomes: You gain 3 life.
        addCard(Zone.BATTLEFIELD, playerA, "Bottle Gnomes");
        addCard(Zone.HAND, playerA, "Lightning Bolt");
        addCard(Zone.HAND, playerA, "Swords to Plowshares");
        addCard(Zone.BATTLEFIELD, playerA, "Mountain");
        addCard(Zone.BATTLEFIELD, playerA, "Plains");
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears"); // 2/2
        addCard(Zone.BATTLEFIELD, playerB, "Memnite"); // 1/1

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Sacrifice");
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        // lethal damage destroys
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", "Grizzly Bears");
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        // neither destroyed nor sacrificed
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Swords to Plowshares", "Memnite");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();

        assertExileCount(playerB, "Memnite", 1);
        List<PermanentExit> exits = getGameView(playerB).getPermanentExits();
        Assert.assertEquals(Arrays.asList(PermanentExit.Reason.SACRIFICED, PermanentExit.Reason.DESTROYED),
                exits.stream().map(PermanentExit::getReason).collect(Collectors.toList()));
        Assert.assertEquals("Bottle Gnomes", currentGame.getCard(exits.get(0).getPermanentId()).getName());
        Assert.assertEquals("Grizzly Bears", currentGame.getCard(exits.get(1).getPermanentId()).getName());
        Assert.assertEquals(2, exits.get(1).getNumber());
    }

    @Test
    public void test_CastingCosts_TellWhatEachWayCostsNow() {
        // Instant and sorcery spells you cast cost {1} less to cast.
        addCard(Zone.BATTLEFIELD, playerA, "Goblin Electromancer");
        // Noncreature spells cost {1} more to cast.
        addCard(Zone.BATTLEFIELD, playerB, "Thalia, Guardian of Thraben");
        // Artifact spells you cast cost {1} less to cast.
        addCard(Zone.BATTLEFIELD, playerA, "Etherium Sculptor");
        addCard(Zone.HAND, playerA, "Grizzly Bears"); // {1}{G}
        addCard(Zone.HAND, playerA, "Sol Ring"); // {1}, one more and one less
        addCard(Zone.HAND, playerA, "Glorious Anthem"); // {1}{W}{W}, one more
        addCard(Zone.HAND, playerA, "Frogmite"); // {4}, affinity for artifacts, one less
        addCard(Zone.HAND, playerA, "Mulldrifter"); // {4}{U}, evoke {2}{U}
        addCard(Zone.HAND, playerA, "Cyclonic Rift"); // {1}{U}, overload {6}{U}; one more and one less
        addCard(Zone.HAND, playerA, "Bonecrusher Giant"); // {2}{R}, Stomp {1}{R}
        addCard(Zone.HAND, playerA, "Island");
        addCard(Zone.HAND, playerB, "Lightning Bolt"); // one more for its own player too

        runCode("costs", 1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> {
            Map<String, String> costs = castingCosts(game, playerA);
            Assert.assertEquals("{1}{G}", costs.get("Grizzly Bears"));
            Assert.assertEquals("{1}", costs.get("Sol Ring"));
            Assert.assertEquals("{1}{W}{W} -> {2}{W}{W}", costs.get("Glorious Anthem"));
            Assert.assertEquals("{4} -> {2}", costs.get("Frogmite")); // the Sculptor makes it cheaper and is an artifact itself
            Assert.assertEquals("{4}{U}, alternative Evoke {2}{U}", costs.get("Mulldrifter"));
            Assert.assertEquals("{1}{U}, alternative Overload {6}{U}", costs.get("Cyclonic Rift"));
            Assert.assertEquals("{2}{R}, alternative Adventure {1}{R}", costs.get("Bonecrusher Giant"));
            Assert.assertNull(costs.get("Island"));
            Assert.assertNull("only one's own", costs.get("Lightning Bolt"));
            Assert.assertEquals("{R} -> {1}{R}", castingCosts(game, playerB).get("Lightning Bolt"));
        });
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();
    }

    @Test
    public void test_CastingCosts_TellWhatElseACardIsUsedFor() {
        addCard(Zone.BATTLEFIELD, playerA, "Fluctuator"); // Cycling abilities you activate cost up to {2} less to activate.
        addCard(Zone.HAND, playerA, "Shark Typhoon"); // {5}{U}, cycling {X}{1}{U}
        addCard(Zone.HAND, playerA, "Boseiju, Who Endures"); // channel {1}{G}
        addCard(Zone.HAND, playerA, "Ingenious Infiltrator"); // {2}{U}{B}, ninjutsu {U}{B}
        addCard(Zone.HAND, playerA, "Ancestral Vision"); // no mana cost, suspend 4 for {U}
        addCard(Zone.HAND, playerA, "Fury"); // {3}{R}{R}, evoke by exiling a red card
        addCard(Zone.HAND, playerA, "Forbid"); // {1}{U}{U}, buyback by discarding two cards
        addCard(Zone.HAND, playerA, "Blood Beckoning"); // {B}, kicker {3}
        addCard(Zone.HAND, playerA, "Life // Death"); // {G} and {1}{B}
        addCard(Zone.HAND, playerA, "Saw It Coming"); // {1}{U}{U}, foretell {1}{U}
        addCard(Zone.GRAVEYARD, playerA, "Deep Analysis"); // flashback {1}{U} and 3 life
        addCard(Zone.GRAVEYARD, playerA, "Appeal // Authority"); // aftermath {1}{W}
        addCard(Zone.GRAVEYARD, playerA, "Anointer Priest"); // embalm {3}{W}
        addCard(Zone.GRAVEYARD, playerA, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Foretell");
        runCode("costs", 1, PhaseStep.BEGIN_COMBAT, playerA, (info, player, game) -> {
            Map<String, String> costs = castingCosts(game, playerA);
            Assert.assertEquals("{5}{U}, ability Cycling {X}{1}{U} -> {X}{U}", costs.get("Shark Typhoon"));
            Assert.assertEquals("ability Channel {1}{G}", costs.get("Boseiju, Who Endures"));
            Assert.assertEquals("{2}{U}{B}, ability Ninjutsu {U}{B} + Return an unblocked attacker you control to hand", costs.get("Ingenious Infiltrator"));
            Assert.assertEquals("action Suspend 4 {U}", costs.get("Ancestral Vision"));
            Assert.assertEquals("{3}{R}{R}, alternative Evoke {0} + exile a red card from your hand", costs.get("Fury"));
            Assert.assertEquals("{1}{U}{U}, additional Buyback {0} + Discard two cards", costs.get("Forbid"));
            Assert.assertEquals("{B}, additional Kicker {3}", costs.get("Blood Beckoning"));
            Assert.assertEquals("alternative Left half {G}, alternative Right half {1}{B}", costs.get("Life // Death"));
            Assert.assertEquals("foretold", "alternative Foretell {1}{U}", costs.get("Saw It Coming"));
            Assert.assertEquals("alternative Flashback {1}{U} + pay 3 life", costs.get("Deep Analysis"));
            Assert.assertEquals("alternative Aftermath {1}{W}", costs.get("Appeal // Authority"));
            Assert.assertEquals("ability Embalm {3}{W}", costs.get("Anointer Priest"));
            Assert.assertNull("no use from there", costs.get("Grizzly Bears"));
        });
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();
    }

    private static Map<String, String> castingCosts(Game game, mage.players.Player player) {
        Map<String, String> costs = new HashMap<>();
        new GameView(game.getState(), game, player.getId(), null).getCastingCosts().forEach((id, ways) ->
                costs.put(game.getCard(id).getName(), ways.stream()
                        .map(way -> (way.getKind() == CastingCost.Kind.SPELL ? "" : way.getKind().name().toLowerCase(Locale.ENGLISH) + " " + way.getWay() + " ")
                                + way.getPrintedCost() + (way.getChange() == 0 ? "" : " -> " + way.getCost())
                                + (way.getOtherCosts().isEmpty() ? "" : " + " + way.getOtherCosts()))
                        .collect(Collectors.joining(", "))));
        return costs;
    }

    private static Spell getSpell(Game game) {
        StackObject object = game.getStack().getFirstOrNull();
        Assert.assertTrue("a spell must be on the stack", object instanceof Spell);
        return (Spell) object;
    }

    private static CardView getSpellView(Game game, TestPlayer viewer) {
        GameView view = new GameView(game.getState(), game, viewer.getId(), null);
        Assert.assertEquals(1, view.getStack().size());
        return view.getStack().values().iterator().next();
    }
}
