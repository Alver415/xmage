package mage.game;

import mage.constants.PhaseStep;
import mage.counters.CounterType;
import mage.game.combat.CombatGroup;
import mage.game.events.DamagedPlayerEvent;
import mage.game.events.GameEvent;
import mage.game.turn.CombatPhase;
import mage.game.turn.Step;
import mage.players.Player;
import mage.util.ObjectIds;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Public combat damage forecast: XMage's own combat played out on a copy of the game, from what is public. Only the
 * battlefield acts in a combat (an ability of a card in a hand or a library describes at most that card), so the copy
 * holds no hidden information that could change the result. Abilities that would trigger are ignored and the stack
 * does not resolve: the forecast is made again once they do. It is unavailable when the simulated combat needs a
 * player's choice.
 */
public final class CombatDamagePreview implements Serializable {

    private static final long serialVersionUID = 1L;
    private final boolean defaultAssignment;
    private final boolean ifUnblocked;
    private final Map<UUID, PlayerResult> players;

    private CombatDamagePreview(boolean defaultAssignment, boolean ifUnblocked, Map<UUID, PlayerResult> players) {
        this.defaultAssignment = defaultAssignment;
        this.ifUnblocked = ifUnblocked;
        this.players = Collections.unmodifiableMap(players);
    }

    public boolean usesDefaultAssignment() {
        return defaultAssignment;
    }

    public Map<UUID, PlayerResult> getPlayers() {
        return players;
    }

    public boolean isIfUnblocked() {
        return ifUnblocked;
    }

    public static final class PlayerResult implements Serializable {
        private static final long serialVersionUID = 1L;

        private final int currentLife;
        private final int combatDamageDealt;
        private final int projectedLife;
        private final int poisonGained;

        private PlayerResult(int currentLife, int combatDamageDealt, int projectedLife, int poisonGained) {
            this.currentLife = currentLife;
            this.combatDamageDealt = combatDamageDealt;
            this.projectedLife = projectedLife;
            this.poisonGained = poisonGained;
        }

        public int getCurrentLife() {
            return currentLife;
        }

        public int getCombatDamageDealt() {
            return combatDamageDealt;
        }

        public int getProjectedLife() {
            return projectedLife;
        }

        public int getPoisonGained() {
            return poisonGained;
        }
    }

    static final class Simulation {
        private final Map<UUID, Integer> damage = new HashMap<>();
        boolean defaultAssignment;

        void record(GameEvent event) {
            if (event instanceof DamagedPlayerEvent && ((DamagedPlayerEvent) event).isCombatDamage()) {
                damage.merge(event.getTargetId(), event.getAmount(), Integer::sum);
            }
        }
    }

    /** Run on the game thread (or an isolated test game). A missing result means the forecast is unavailable. */
    public static CombatDamagePreview calculate(Game game) {
        if (!(game instanceof GameImpl) || !canPreview(game)) {
            return null;
        }

        Simulation simulation = new Simulation();
        Game copy = ((GameImpl) game).forkCombatDamagePreview(simulation);
        try (ObjectIds.Scope ignored = ObjectIds.useGame(copy)) {
            ((CombatPhase) copy.getPhase()).previewDamage(copy);
        } catch (UnsupportedChoice ignored) {
            return null;
        }

        Set<UUID> defending = new HashSet<>();
        for (CombatGroup group : game.getCombat().getGroups()) {
            defending.add(group.getDefenderId());
        }
        Map<UUID, PlayerResult> players = new LinkedHashMap<>();
        for (Player player : game.getPlayers().values()) {
            UUID id = player.getId();
            Player projected = copy.getPlayer(id);
            int damage = simulation.damage.getOrDefault(id, 0);
            int poison = projected.getCountersCount(CounterType.POISON) - player.getCountersCount(CounterType.POISON);
            if (defending.contains(id) || damage != 0 || poison != 0 || player.getLife() != projected.getLife()) {
                players.put(id, new PlayerResult(player.getLife(), damage, projected.getLife(), poison));
            }
        }
        return new CombatDamagePreview(simulation.defaultAssignment, game.getStep().getType() == PhaseStep.DECLARE_ATTACKERS, players);
    }

    /**
     * What a forecast depends on, as a value: two equal moments have the same forecast. Effects applied, the step, the
     * stack, and the combat itself (declaring attackers applies no effects).
     */
    static Object moment(Game game) {
        GameState state = game.getState();
        Step step = game.getStep();
        List<Object> moment = new ArrayList<>(Arrays.asList(state.getApplyEffectsCounter(), state.getStepNum(),
                step == null ? null : step.getStepPart(), game.getStack().size()));
        for (CombatGroup group : game.getCombat().getGroups()) {
            moment.add(group.getDefenderId());
            moment.add(new ArrayList<>(group.getAttackers()));
            moment.add(new ArrayList<>(group.getBlockers()));
        }
        return moment;
    }

    private static boolean canPreview(Game game) {
        Step step = game.getStep();
        GameState state = game.getState();
        return !game.isSimulation() && !game.isPaused() && !game.executingRollback() && !state.isGameOver()
                && game.getPhase() instanceof CombatPhase && step != null
                // Attackers and blockers are chosen in their step's begin part: the forecast shows the choice so far.
                && (step.getStepPart() == Step.StepPart.PRIORITY
                    || step.getStepPart() == Step.StepPart.PRE && (step.getType() == PhaseStep.DECLARE_ATTACKERS
                        || step.getType() == PhaseStep.DECLARE_BLOCKERS))
                && (step.getType() == PhaseStep.DECLARE_ATTACKERS || step.getType() == PhaseStep.DECLARE_BLOCKERS
                    || step.getType() == PhaseStep.FIRST_COMBAT_DAMAGE)
                && !game.getCombat().noAttackers() && !game.getTurn().isEndTurnRequested();
    }

    /** A rules choice that the public forecast does not make on a player's behalf. */
    public static final class UnsupportedChoice extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}
