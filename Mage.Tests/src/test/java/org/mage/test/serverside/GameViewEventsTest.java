package org.mage.test.serverside;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.game.DamageDealt;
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
import java.util.List;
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
