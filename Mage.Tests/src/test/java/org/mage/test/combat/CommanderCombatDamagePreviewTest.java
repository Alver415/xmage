package org.mage.test.combat;

import mage.abilities.Ability;
import mage.constants.PhaseStep;
import mage.constants.RangeOfInfluence;
import mage.constants.Zone;
import mage.counters.CounterType;
import mage.game.CombatDamagePreview;
import mage.game.Game;
import mage.view.GameView;
import org.junit.Test;
import org.mage.test.player.TestComputerPlayer;
import org.mage.test.player.TestPlayer;
import org.mage.test.serverside.base.CardTestCommanderDuelBase;

import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mage.test.player.TestPlayer.CHOICE_SKIP;

public class CommanderCombatDamagePreviewTest extends CardTestCommanderDuelBase {

    private Consumer<Game> onSelectedAttackers;
    private Consumer<Game> onSelectedBlockers;

    @Override
    protected TestPlayer createNewPlayer(String name, RangeOfInfluence range) {
        return new TestPlayer(new TestComputerPlayer(name, range)) {
            @Override
            public void selectAttackers(Game game, UUID attackingPlayerId) {
                super.selectAttackers(game, attackingPlayerId);
                if (onSelectedAttackers != null && game.getTurnNum() == 1) {
                    onSelectedAttackers.accept(game);
                }
            }

            @Override
            public void selectBlockers(Ability source, Game game, UUID defendingPlayerId) {
                super.selectBlockers(source, game, defendingPlayerId);
                if (onSelectedBlockers != null && game.getTurnNum() == 1) {
                    onSelectedBlockers.accept(game);
                }
            }
        };
    }

    @Test
    public void taxCollectorForecastAppearsDuringSelectionAndMatchesActualDamage() {
        addCard(Zone.BATTLEFIELD, playerA, "Tax Collector");
        addCard(Zone.BATTLEFIELD, playerB, "Guide of Souls");
        addCard(Zone.BATTLEFIELD, playerB, "Skullclamp");
        addCard(Zone.HAND, playerB, "Ixidron");
        addCard(Zone.HAND, playerB, "Oblivion Ring");
        attack(1, playerA, "Tax Collector");

        onSelectedAttackers = this::assertUnblockedPreviewForBothPlayers;
        runCode("forecast after attackers are confirmed", 1, PhaseStep.DECLARE_ATTACKERS, playerA,
                (info, player, game) -> assertUnblockedPreviewForBothPlayers(game));
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertLife(playerB, 38);
    }

    @Test
    public void provisionalForecastIgnoresAnAttackTrigger() {
        // Guide of Souls' attack trigger fires on the copy too: the forecast ignores it (it is made again once it resolves).
        addCard(Zone.BATTLEFIELD, playerA, "Guide of Souls");
        attack(1, playerA, "Guide of Souls");

        onSelectedAttackers = game -> {
            CombatDamagePreview preview = CombatDamagePreview.calculate(game);
            assertNotNull(preview);
            assertEquals(39, preview.getPlayers().get(playerB.getId()).getProjectedLife());
        };
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertLife(playerB, 39);
    }

    @Test
    public void forecastAppearsWhileTheDefenderChoosesBlockers() {
        // Blockers are chosen in the declare blockers step's begin part, before any priority: the defender still sees
        // the forecast, with the blocks chosen so far.
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerA, "Hill Giant");
        addCard(Zone.BATTLEFIELD, playerB, "Silvercoat Lion");
        attack(1, playerA, "Grizzly Bears");
        attack(1, playerA, "Hill Giant");
        block(1, playerB, "Silvercoat Lion", "Grizzly Bears");

        onSelectedBlockers = game -> {
            for (UUID viewer : new UUID[]{playerA.getId(), playerB.getId()}) {
                CombatDamagePreview preview = new GameView(game.getState(), game, viewer, null).getCombatPreview();
                assertNotNull(preview);
                assertFalse(preview.isIfUnblocked());
                CombatDamagePreview.PlayerResult defender = preview.getPlayers().get(playerB.getId());
                assertEquals(3, defender.getCombatDamageDealt());
                assertEquals(37, defender.getProjectedLife());
            }
        };
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertLife(playerB, 37);
    }

    @Test
    public void grantedTrampleIsForecastBeforeAndAfterBlocks() {
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerA, "Forest");
        addCard(Zone.HAND, playerA, "Charge Through");
        addCard(Zone.BATTLEFIELD, playerB, "Inti, Seneschal of the Sun");
        addCard(Zone.BATTLEFIELD, playerB, "Temple Garden");
        addCard(Zone.BATTLEFIELD, playerB, "Llanowar Elves");
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Charge Through", "Grizzly Bears");
        attack(1, playerA, "Grizzly Bears");
        block(1, playerB, "Llanowar Elves", "Grizzly Bears");
        setChoice(playerA, CHOICE_SKIP);

        onSelectedAttackers = this::assertUnblockedPreviewForBothPlayers;
        runCode("forecast after the blocker is confirmed", 1, PhaseStep.DECLARE_BLOCKERS, playerA, (info, player, game) -> {
            for (UUID viewer : new UUID[]{playerA.getId(), playerB.getId()}) {
                CombatDamagePreview preview = new GameView(game.getState(), game, viewer, null).getCombatPreview();
                assertNotNull(preview);
                assertFalse(preview.isIfUnblocked());
                CombatDamagePreview.PlayerResult defender = preview.getPlayers().get(playerB.getId());
                assertEquals(40, defender.getCurrentLife());
                assertEquals(1, defender.getCombatDamageDealt());
                assertEquals(39, defender.getProjectedLife());
            }
        });
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertLife(playerB, 39);
    }

    @Test
    public void resolvedTreasureTransformationPreservesToxicForecast() {
        addCard(Zone.BATTLEFIELD, playerA, "Island", 3);
        addCard(Zone.BATTLEFIELD, playerA, "Skrelv, Defector Mite");
        addCard(Zone.HAND, playerA, "Kitesail Larcenist");
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Kitesail Larcenist");
        addTarget(playerA, TestPlayer.TARGET_SKIP);
        addTarget(playerA, "Grizzly Bears");
        attack(1, playerA, "Skrelv, Defector Mite");

        onSelectedAttackers = game -> assertToxicForecast(game, true);
        runCode("forecast after blockers", 1, PhaseStep.DECLARE_BLOCKERS, playerA,
                (info, player, game) -> assertToxicForecast(game, false));
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertLife(playerB, 39);
        assertCounterCount(playerB, CounterType.POISON, 1);
    }

    private void assertToxicForecast(Game game, boolean ifUnblocked) {
        for (UUID viewer : new UUID[]{playerA.getId(), playerB.getId()}) {
            CombatDamagePreview preview = new GameView(game.getState(), game, viewer, null).getCombatPreview();
            assertNotNull(preview);
            assertEquals(ifUnblocked, preview.isIfUnblocked());
            CombatDamagePreview.PlayerResult defender = preview.getPlayers().get(playerB.getId());
            assertEquals(40, defender.getCurrentLife());
            assertEquals(1, defender.getCombatDamageDealt());
            assertEquals(39, defender.getProjectedLife());
            assertEquals(1, defender.getPoisonGained());
        }
    }

    private void assertUnblockedPreviewForBothPlayers(Game game) {
        for (UUID viewer : new UUID[]{playerA.getId(), playerB.getId()}) {
            CombatDamagePreview preview = new GameView(game.getState(), game, viewer, null).getCombatPreview();
            assertNotNull(preview);
            assertTrue(preview.isIfUnblocked());
            CombatDamagePreview.PlayerResult defender = preview.getPlayers().get(playerB.getId());
            assertEquals(40, defender.getCurrentLife());
            assertEquals(2, defender.getCombatDamageDealt());
            assertEquals(38, defender.getProjectedLife());
        }
        assertEquals(40, game.getPlayer(playerB.getId()).getLife());
    }
}
