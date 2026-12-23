package org.mage.test.combat;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import mage.game.CombatDamagePreview;
import mage.view.GameView;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mage.test.player.TestPlayer.CHOICE_SKIP;

public class CombatDamagePreviewTest extends CardTestPlayerBase {

    @Test
    public void blockedTrampleMatchesActualDefaultAssignment() {
        addCard(Zone.BATTLEFIELD, playerA, "Duskdale Wurm");
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");
        addCard(Zone.HAND, playerB, "Soul Warden");
        addCard(Zone.HAND, playerB, "Glorious Anthem");
        attack(1, playerA, "Duskdale Wurm");
        block(1, playerB, "Grizzly Bears", "Duskdale Wurm");
        setChoice(playerA, CHOICE_SKIP); // Use the engine's default assignment in the real game too.

        runCode("conditional forecast before blockers", 1, PhaseStep.DECLARE_ATTACKERS, playerA, (info, player, game) -> {
            CombatDamagePreview preview = CombatDamagePreview.calculate(game);
            assertNotNull(preview);
            assertTrue(preview.isIfUnblocked());
            assertEquals(13, preview.getPlayers().get(playerB.getId()).getProjectedLife());
        });
        AtomicReference<CombatDamagePreview.PlayerResult> defender = new AtomicReference<>();
        runCode("forecast accepted blockers", 1, PhaseStep.DECLARE_BLOCKERS, playerA, (info, player, game) -> {
            assertEquals(20, game.getPlayer(playerB.getId()).getLife());
            CombatDamagePreview preview = new GameView(game.getState(), game, playerA.getId(), null).getCombatPreview();
            assertNotNull(preview);
            assertTrue(preview.usesDefaultAssignment());
            defender.set(preview.getPlayers().get(playerB.getId()));
            assertNotNull(defender.get());
            assertEquals(20, defender.get().getCurrentLife());
            assertEquals(5, defender.get().getCombatDamageDealt());
            assertEquals(15, defender.get().getProjectedLife());
            GameView defenderView = new GameView(game.getState(), game, playerB.getId(), null);
            assertEquals(15, defenderView.getCombatPreview().getPlayers().get(playerB.getId()).getProjectedLife());
            assertEquals(20, game.getPlayer(playerB.getId()).getLife());
        });
        runCode("preview expires once the damage has been dealt", 1, PhaseStep.COMBAT_DAMAGE, playerA,
                (info, player, game) -> assertNull(CombatDamagePreview.calculate(game)));
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        setStrictChooseMode(true);
        execute();

        assertNotNull(defender.get());
        assertLife(playerB, defender.get().getProjectedLife());
        assertGraveyardCount(playerB, "Grizzly Bears", 1);
    }

    @Test
    public void everyViewOfOneMomentSharesTheGamesForecast() {
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerA, "Duskdale Wurm");
        attack(1, playerA, "Grizzly Bears");

        runCode("one forecast per moment", 1, PhaseStep.DECLARE_BLOCKERS, playerA, (info, player, game) -> {
            CombatDamagePreview forAttacker = new GameView(game.getState(), game, playerA.getId(), null).getCombatPreview();
            CombatDamagePreview forDefender = new GameView(game.getState(), game, playerB.getId(), null).getCombatPreview();
            assertNotNull(forAttacker);
            assertSame("computed once, then shared", forAttacker, forDefender);
            assertEquals(18, forAttacker.getPlayers().get(playerB.getId()).getProjectedLife());

            // The combat changes without any effect applied: the next view gets a new forecast.
            game.getCombat().removeAttacker(game.getBattlefield().getAllActivePermanents().stream()
                    .filter(permanent -> permanent.getName().equals("Grizzly Bears")).findFirst().get().getId(), game);
            assertNotSame(forAttacker, game.getCombatDamagePreview());
        });
        setStopAt(1, PhaseStep.END_COMBAT);
        execute();
    }

    @Test
    public void fogPreventsTrampleDamageInForecastAndActualCombat() {
        addCard(Zone.BATTLEFIELD, playerA, "Duskdale Wurm");
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerB, "Forest");
        addCard(Zone.HAND, playerB, "Fog");
        attack(1, playerA, "Duskdale Wurm");
        block(1, playerB, "Grizzly Bears", "Duskdale Wurm");
        castSpell(1, PhaseStep.DECLARE_ATTACKERS, playerB, "Fog");
        setChoice(playerA, CHOICE_SKIP);
        runCode("forecast with Fog active", 1, PhaseStep.DECLARE_BLOCKERS, playerA, (info, player, game) -> {
            CombatDamagePreview preview = CombatDamagePreview.calculate(game);
            assertNotNull(preview);
            CombatDamagePreview.PlayerResult defender = preview.getPlayers().get(playerB.getId());
            assertEquals(0, defender.getCombatDamageDealt());
            assertEquals(20, defender.getProjectedLife());
        });
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        setStrictChooseMode(true);
        execute();

        assertLife(playerB, 20);
        assertPermanentCount(playerB, "Grizzly Bears", 1);
    }

    @Test
    public void doubleStrikeForecastUpdatesAfterFirstDamage() {
        addCard(Zone.BATTLEFIELD, playerA, "Boros Swiftblade");
        attack(1, playerA, "Boros Swiftblade");
        runCode("both damage steps", 1, PhaseStep.DECLARE_BLOCKERS, playerA, (info, player, game) -> {
            CombatDamagePreview preview = CombatDamagePreview.calculate(game);
            assertNotNull(preview);
            CombatDamagePreview.PlayerResult defender = preview.getPlayers().get(playerB.getId());
            assertEquals(2, defender.getCombatDamageDealt());
            assertEquals(18, defender.getProjectedLife());
        });
        runCode("only regular damage remains", 1, PhaseStep.FIRST_COMBAT_DAMAGE, playerA, (info, player, game) -> {
            CombatDamagePreview preview = CombatDamagePreview.calculate(game);
            assertNotNull(preview);
            CombatDamagePreview.PlayerResult defender = preview.getPlayers().get(playerB.getId());
            assertEquals(19, defender.getCurrentLife());
            assertEquals(1, defender.getCombatDamageDealt());
            assertEquals(18, defender.getProjectedLife());
        });
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        setStrictChooseMode(true);
        execute();

        assertLife(playerB, 18);
    }

    @Test
    public void infectDealsDamageWithoutReducingForecastLife() {
        addCard(Zone.BATTLEFIELD, playerA, "Glistener Elf");
        attack(1, playerA, "Glistener Elf");
        runCode("infect forecast", 1, PhaseStep.DECLARE_BLOCKERS, playerA, (info, player, game) -> {
            CombatDamagePreview preview = CombatDamagePreview.calculate(game);
            assertNotNull(preview);
            CombatDamagePreview.PlayerResult defender = preview.getPlayers().get(playerB.getId());
            assertEquals(1, defender.getCombatDamageDealt());
            assertEquals(1, defender.getPoisonGained());
            assertEquals(20, defender.getProjectedLife());
        });
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        setStrictChooseMode(true);
        execute();

        assertLife(playerB, 20);
        assertEquals(1, playerB.getCountersCount(CounterType.POISON));
    }
}
