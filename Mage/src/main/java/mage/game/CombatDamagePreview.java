package mage.game;

import mage.abilities.Ability;
import mage.abilities.StaticAbility;
import mage.abilities.common.AttacksWithCreaturesTriggeredAbility;
import mage.abilities.common.AsEntersBattlefieldAbility;
import mage.abilities.common.CantBlockAbility;
import mage.abilities.common.DiesAttachedTriggeredAbility;
import mage.abilities.common.EntersBattlefieldAbility;
import mage.abilities.common.EntersBattlefieldControlledTriggeredAbility;
import mage.abilities.common.EntersBattlefieldTriggeredAbility;
import mage.abilities.common.LeavesBattlefieldTriggeredAbility;
import mage.abilities.common.SimpleStaticAbility;
import mage.abilities.effects.ContinuousEffect;
import mage.abilities.effects.ContinuousEffectsList;
import mage.abilities.effects.EntersBattlefieldEffect;
import mage.abilities.effects.common.DiscardOneOrMoreCardsTriggeredAbility;
import mage.abilities.effects.common.PreventAllDamageByAllPermanentsEffect;
import mage.abilities.effects.common.asthought.PlayFromNotOwnHandZoneTargetEffect;
import mage.abilities.effects.common.combat.CantBlockSourceEffect;
import mage.abilities.effects.common.continuous.BecomesCreatureTargetEffect;
import mage.abilities.effects.common.continuous.BoostEquippedEffect;
import mage.abilities.effects.common.continuous.CommanderReplacementEffect;
import mage.abilities.effects.common.continuous.GainAbilityTargetEffect;
import mage.abilities.effects.common.continuous.SetBasePowerSourceEffect;
import mage.abilities.effects.common.continuous.SetBasePowerToughnessSourceEffect;
import mage.abilities.effects.common.cost.CommanderCostModification;
import mage.abilities.effects.common.cost.SpellsCostIncreasingAllEffect;
import mage.abilities.effects.common.ruleModifying.CastOnlyDuringPhaseStepSourceEffect;
import mage.abilities.effects.common.ruleModifying.CastOnlyOneCommanderPerGameEffect;
import mage.abilities.effects.keyword.FinalityCounterEffect;
import mage.abilities.effects.keyword.ShieldCounterEffect;
import mage.abilities.effects.keyword.StunCounterEffect;
import mage.abilities.keyword.DeathtouchAbility;
import mage.abilities.keyword.DefenderAbility;
import mage.abilities.keyword.DoubleStrikeAbility;
import mage.abilities.keyword.FearAbility;
import mage.abilities.keyword.FirstStrikeAbility;
import mage.abilities.keyword.FlyingAbility;
import mage.abilities.keyword.HasteAbility;
import mage.abilities.keyword.IndestructibleAbility;
import mage.abilities.keyword.InfectAbility;
import mage.abilities.keyword.IntimidateAbility;
import mage.abilities.keyword.LifelinkAbility;
import mage.abilities.keyword.ReachAbility;
import mage.abilities.keyword.ToxicAbility;
import mage.abilities.keyword.TrampleAbility;
import mage.abilities.keyword.TrampleOverPlaneswalkersAbility;
import mage.abilities.keyword.VigilanceAbility;
import mage.abilities.keyword.WardAbility;
import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import mage.game.combat.CombatGroup;
import mage.game.command.Commander;
import mage.game.command.emblems.RadiationEmblem;
import mage.game.events.DamagedPlayerEvent;
import mage.game.events.GameEvent;
import mage.game.permanent.Permanent;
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
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Public forecast for an empty stack and supported public combat effects. */
public final class CombatDamagePreview implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final Set<Class<?>> PUBLIC_KEYWORDS = new HashSet<>(Arrays.asList(
            DeathtouchAbility.class, DefenderAbility.class, DoubleStrikeAbility.class, FirstStrikeAbility.class,
            FearAbility.class, FlyingAbility.class, HasteAbility.class, IndestructibleAbility.class,
            InfectAbility.class, IntimidateAbility.class,
            LifelinkAbility.class, ReachAbility.class, ToxicAbility.class, TrampleAbility.class,
            TrampleOverPlaneswalkersAbility.class, VigilanceAbility.class));
    private static final Set<Class<?>> PUBLIC_TRIGGER_CHECKS = new HashSet<>(Arrays.asList(
            AttacksWithCreaturesTriggeredAbility.class, DiesAttachedTriggeredAbility.class,
            DiscardOneOrMoreCardsTriggeredAbility.class,
            EntersBattlefieldControlledTriggeredAbility.class, EntersBattlefieldTriggeredAbility.class,
            LeavesBattlefieldTriggeredAbility.class, WardAbility.class));
    private static final Set<Class<?>> PUBLIC_EVASION_EFFECTS = Stream.of(
                    FearAbility.getInstance(), FlyingAbility.getInstance(), IntimidateAbility.getInstance())
            .flatMap(ability -> ability.getEffects().stream())
            .map(Object::getClass)
            .collect(Collectors.toSet());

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
        if (game.isSimulation() || game.isPaused() || game.executingRollback() || state.isGameOver()
                || !(game.getPhase() instanceof CombatPhase) || step == null
                || (step.getStepPart() != Step.StepPart.PRIORITY && !(step.getType() == PhaseStep.DECLARE_ATTACKERS
                    && step.getStepPart() == Step.StepPart.PRE))
                || (step.getType() != PhaseStep.DECLARE_ATTACKERS && step.getType() != PhaseStep.DECLARE_BLOCKERS
                    && step.getType() != PhaseStep.FIRST_COMBAT_DAMAGE)
                || game.getCombat().noAttackers() || !game.getStack().isEmpty() || state.hasSimultaneousEvents()
                || game.getTurn().isEndTurnRequested() || !state.getTurnMods().isEmpty()
                || !hasOnlySupportedEffects(game)
                || !state.getDelayed().isEmpty()
                || state.getCommand().stream().anyMatch(object -> !(object instanceof Commander))) {
            return false;
        }
        for (Player player : game.getPlayers().values()) {
            if (!state.getTriggered(player.getId()).isEmpty()) {
                return false;
            }
        }
        Set<UUID> radiation = new HashSet<>();
        state.getHelperEmblems().stream().filter(emblem -> emblem instanceof RadiationEmblem)
                .forEach(emblem -> radiation.add(emblem.getId()));
        if (state.getTriggers().values().stream().anyMatch(ability ->
                !radiation.contains(ability.getSourceId()) && !PUBLIC_TRIGGER_CHECKS.contains(ability.getClass())
                        && !isOutsideAbilityZone(state, ability))) {
            return false;
        }
        for (Permanent permanent : game.getBattlefield().getAllActivePermanents()) {
            if (permanent.isFaceDown(game) || permanent.getAbilities().stream().anyMatch(ability -> !isPublic(ability))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isPublic(Ability ability) {
        return ability.getAbilityType().isActivatedAbility() || ability.getAbilityType().isPlayCardAbility()
                || ability.getClass() == SimpleStaticAbility.class
                || ability.getClass() == AsEntersBattlefieldAbility.class
                || ability.getClass() == CantBlockAbility.class
                || ability.getClass() == EntersBattlefieldAbility.class
                || PUBLIC_KEYWORDS.contains(ability.getClass()) || PUBLIC_TRIGGER_CHECKS.contains(ability.getClass());
    }

    private static boolean hasOnlySupportedEffects(Game game) {
        for (ContinuousEffectsList<?> effects : game.getContinuousEffects().allEffectsLists) {
            for (ContinuousEffect effect : effects) {
                if (isPublicEffect(effect)
                        || (effect.getClass() == BecomesCreatureTargetEffect.class
                        && !game.getCombat().hasFirstOrDoubleStrike(game)
                        && ((BecomesCreatureTargetEffect) effect).isFixedTreasureTransformation())) {
                    continue;
                }
                Set<Ability> sources = effects.getAbility(effect.getId());
                if (sources != null && !sources.isEmpty()
                        && (effect.getClass() == SetBasePowerSourceEffect.class
                        || effect.getClass() == SetBasePowerToughnessSourceEffect.class)
                        && sources.stream().allMatch(source -> game.getPermanent(source.getSourceId()) == null)) {
                    continue;
                }
                // Effects from resolved spells can outlive their source's zone. Only skip inactive static abilities.
                if (sources == null || sources.isEmpty() || sources.stream().anyMatch(source ->
                        !(source instanceof StaticAbility) || !isOutsideAbilityZone(game.getState(), source))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isOutsideAbilityZone(GameState state, Ability ability) {
        Zone currentZone = state.getZone(ability.getSourceId());
        return currentZone != null && !ability.getZone().match(currentZone);
    }

    private static boolean isPublicEffect(ContinuousEffect effect) {
        Class<?> kind = effect.getClass();
        return kind == ShieldCounterEffect.class || kind == StunCounterEffect.class
                || kind == FinalityCounterEffect.class || kind == CommanderReplacementEffect.class
                || kind == CommanderCostModification.class || kind == CastOnlyOneCommanderPerGameEffect.class
                || kind == SpellsCostIncreasingAllEffect.class || kind == CastOnlyDuringPhaseStepSourceEffect.class
                || kind == EntersBattlefieldEffect.class || kind == PlayFromNotOwnHandZoneTargetEffect.class
                || kind == CantBlockSourceEffect.class
                || (kind == GainAbilityTargetEffect.class
                    && ((GainAbilityTargetEffect) effect).grantsTrampleToFixedPermanents())
                || PUBLIC_EVASION_EFFECTS.contains(kind)
                || (kind == BoostEquippedEffect.class && ((BoostEquippedEffect) effect).hasFixedBoost())
                || (kind == PreventAllDamageByAllPermanentsEffect.class
                    && ((PreventAllDamageByAllPermanentsEffect) effect).isUnfiltered());
    }

    /** A rules choice that the public forecast does not make on a player's behalf. */
    public static final class UnsupportedChoice extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}
