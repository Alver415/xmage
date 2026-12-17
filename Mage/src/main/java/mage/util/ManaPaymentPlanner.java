package mage.util;

import mage.ConditionalMana;
import mage.Mana;
import mage.abilities.Ability;
import mage.abilities.common.BecomesTappedSourceTriggeredAbility;
import mage.abilities.costs.Cost;
import mage.abilities.costs.common.TapSourceCost;
import mage.abilities.costs.mana.*;
import mage.abilities.mana.ActivatedManaAbilityImpl;
import mage.constants.ColoredManaSymbol;
import mage.constants.ManaType;
import mage.constants.Zone;
import mage.game.Game;
import mage.game.permanent.Permanent;

import java.util.*;

/**
 * Plans how a human player's untapped permanents pay a mana cost (the "auto" answer to a mana payment), so that
 * paying {3}{G}{G} does not take five clicks.
 * <p>
 * It plans only what is obvious, and only a complete payment:
 * <ul>
 * <li>Sources are "free" mana abilities: {T} as the only cost, one effect, no conditional mana, on a permanent that
 * does not trigger when it becomes tapped (City of Brass). Abilities that cost life, mana or a sacrifice are left
 * to the player.</li>
 * <li>Costs are colored, colorless, two-color hybrid and generic symbols. Anything else (Phyrexian, snow, {2/W},
 * filtered generic, sources restricted by the cost) is left to the player.</li>
 * <li>Single-color sources go before flexible ones (duals, Command Tower); lands before other permanents, creatures
 * last.</li>
 * <li>Without a complete payment there is no plan: nothing should be tapped.</li>
 * </ul>
 * Mana already in the pool is not planned: the pool's automatic payment spends it before the player is asked.
 */
public final class ManaPaymentPlanner {

    /** Activate {@link #ability} for one {@link #type} of mana (a color choice it asks picks that type). */
    public static final class Step {
        public final ActivatedManaAbilityImpl ability;
        public final ManaType type;

        Step(ActivatedManaAbilityImpl ability, ManaType type) {
            this.ability = ability;
            this.type = type;
        }

        @Override
        public String toString() {
            return type + " from " + ability.getSourceId();
        }
    }

    private static final int NODE_LIMIT = 20000;
    private static final ManaType[] COLORS = {ManaType.WHITE, ManaType.BLUE, ManaType.BLACK, ManaType.RED, ManaType.GREEN};
    private static final ManaType[] TYPES = {ManaType.WHITE, ManaType.BLUE, ManaType.BLACK, ManaType.RED, ManaType.GREEN, ManaType.COLORLESS};

    private static final class Option {
        final ActivatedManaAbilityImpl ability;
        final int amount;

        Option(ActivatedManaAbilityImpl ability, int amount) {
            this.ability = ability;
            this.amount = amount;
        }
    }

    private static final class Source {
        final int rank; // 0 land, 1 other noncreature, 2 creature
        final Map<ManaType, Option> options = new EnumMap<>(ManaType.class);
        ManaType chosen;
        int left;

        Source(int rank) {
            this.rank = rank;
        }

        String signature() {
            StringBuilder sb = new StringBuilder().append(rank);
            for (Map.Entry<ManaType, Option> entry : options.entrySet()) {
                sb.append(entry.getKey().name().charAt(0)).append(entry.getValue().amount);
            }
            return sb.toString();
        }

        boolean onlyColorless() {
            return options.size() == 1 && options.containsKey(ManaType.COLORLESS);
        }

        int maxAmount() {
            int max = 0;
            for (Option option : options.values()) {
                max = Math.max(max, option.amount);
            }
            return max;
        }
    }

    private final List<Set<ManaType>> pips = new ArrayList<>();
    private int generic;
    private final List<Source> sources = new ArrayList<>();
    private int nodes;

    private ManaPaymentPlanner() {
    }

    /**
     * The mana abilities to activate, in order, for {@code playerId} to pay all of {@code unpaid}; null when there is
     * no complete payment from free sources, or the cost is not one this plans.
     */
    public static List<Step> plan(Game game, UUID playerId, ManaCost unpaid) {
        ManaPaymentPlanner planner = new ManaPaymentPlanner();
        if (!planner.readCost(unpaid)) {
            return null;
        }
        if (planner.pips.isEmpty() && planner.generic == 0) {
            return null;
        }
        planner.readSources(game, playerId);
        return planner.solve();
    }

    /** A one-symbol cost of {@code type}: what a color choice made while activating a planned step should pick. */
    public static ManaCost costFor(ManaType type) {
        switch (type) {
            case WHITE:
                return new ColoredManaCost(ColoredManaSymbol.W);
            case BLUE:
                return new ColoredManaCost(ColoredManaSymbol.U);
            case BLACK:
                return new ColoredManaCost(ColoredManaSymbol.B);
            case RED:
                return new ColoredManaCost(ColoredManaSymbol.R);
            case GREEN:
                return new ColoredManaCost(ColoredManaSymbol.G);
            default:
                return new GenericManaCost(1);
        }
    }

    private boolean readCost(ManaCost cost) {
        if (cost instanceof ManaCosts) {
            for (Object part : (ManaCosts<?>) cost) {
                if (!readCost((ManaCost) part)) {
                    return false;
                }
            }
            return true;
        }
        if (cost.isPaid()) {
            return true;
        }
        if (cost.getSourceFilter() != null) {
            return false;
        }
        if (cost instanceof ColoredManaCost || cost instanceof HybridManaCost) {
            Set<ManaType> types = EnumSet.noneOf(ManaType.class);
            for (ColoredManaSymbol symbol : ColoredManaSymbol.values()) {
                if (cost.containsColor(symbol)) {
                    types.add(typeOf(symbol));
                }
            }
            if (types.isEmpty()) {
                return false;
            }
            pips.add(types);
            return true;
        }
        if (cost instanceof ColorlessManaCost) {
            for (int i = 0; i < cost.manaValue(); i++) {
                pips.add(EnumSet.of(ManaType.COLORLESS));
            }
            return true;
        }
        if (cost instanceof GenericManaCost) {
            // A generic cost with a mana filter shows as other symbols than {N}: not planned.
            if (!cost.getText().matches("\\{\\d+}")) {
                return false;
            }
            generic += cost.manaValue();
            return true;
        }
        return false;
    }

    private static ManaType typeOf(ColoredManaSymbol symbol) {
        switch (symbol) {
            case W:
                return ManaType.WHITE;
            case U:
                return ManaType.BLUE;
            case B:
                return ManaType.BLACK;
            case R:
                return ManaType.RED;
            default:
                return ManaType.GREEN;
        }
    }

    private void readSources(Game game, UUID playerId) {
        for (Permanent permanent : game.getBattlefield().getAllActivePermanents(playerId)) {
            if (permanent.isTapped()) {
                continue;
            }
            boolean drawback = false;
            for (Ability ability : permanent.getAbilities(game)) {
                drawback |= ability instanceof BecomesTappedSourceTriggeredAbility;
            }
            if (drawback) {
                continue;
            }
            Source source = new Source(permanent.isLand(game) ? 0 : permanent.isCreature(game) ? 2 : 1);
            for (ActivatedManaAbilityImpl ability : permanent.getAbilities(game).getActivatedManaAbilities(Zone.BATTLEFIELD)) {
                if (!isFree(ability) || !ability.canActivate(playerId, game).canActivate()) {
                    continue;
                }
                for (Mana mana : ability.getNetMana(game)) {
                    if (mana instanceof ConditionalMana || mana.getGeneric() > 0) {
                        continue;
                    }
                    if (mana.getAny() > 0) {
                        if (mana.count() == mana.getAny()) {
                            for (ManaType color : COLORS) {
                                offer(source, color, ability, mana.getAny());
                            }
                        }
                        continue;
                    }
                    ManaType only = null;
                    for (ManaType type : TYPES) {
                        if (mana.get(type) > 0) {
                            only = only == null ? type : ManaType.GENERIC; // more than one type: not planned
                        }
                    }
                    if (only != null && only != ManaType.GENERIC) {
                        offer(source, only, ability, mana.get(only));
                    }
                }
            }
            if (!source.options.isEmpty()) {
                sources.add(source);
            }
        }
        // Least flexible first, then lands, then other permanents, creatures last.
        sources.sort(Comparator.comparingInt((Source s) -> s.options.size()).thenComparingInt(s -> s.rank));
    }

    private static void offer(Source source, ManaType type, ActivatedManaAbilityImpl ability, int amount) {
        Option known = source.options.get(type);
        if (known == null || known.amount < amount) {
            source.options.put(type, new Option(ability, amount));
        }
    }

    /** {T} as the only cost and one effect: nothing but the mana happens. */
    private static boolean isFree(ActivatedManaAbilityImpl ability) {
        if (!ability.getManaCostsToPay().isEmpty() || ability.getCosts().isEmpty() || ability.getEffects().size() != 1) {
            return false;
        }
        for (Cost cost : ability.getCosts()) {
            if (!(cost instanceof TapSourceCost)) {
                return false;
            }
        }
        return true;
    }

    private List<Step> solve() {
        // The most constrained symbols first.
        pips.sort(Comparator.comparingInt(this::candidates));
        if (!assign(0)) {
            return null;
        }
        int need = generic;
        for (Source source : sources) {
            if (source.chosen != null && need > 0) {
                int used = Math.min(need, source.left);
                source.left -= used;
                need -= used;
            }
        }
        if (need > 0) {
            List<Source> spare = new ArrayList<>();
            for (Source source : sources) {
                if (source.chosen == null) {
                    spare.add(source);
                }
            }
            // Generic mana: colorless-only sources first, then the least flexible; lands before creatures.
            spare.sort(Comparator.comparingInt((Source s) -> s.onlyColorless() ? 0 : 1)
                    .thenComparingInt(s -> s.options.size())
                    .thenComparingInt(s -> s.rank)
                    .thenComparingInt(s -> -s.maxAmount()));
            for (Source source : spare) {
                if (need <= 0) {
                    break;
                }
                ManaType best = null;
                for (Map.Entry<ManaType, Option> entry : source.options.entrySet()) {
                    if (best == null || entry.getKey() == ManaType.COLORLESS
                            || (best != ManaType.COLORLESS && entry.getValue().amount > source.options.get(best).amount)) {
                        best = entry.getKey();
                    }
                }
                source.chosen = best;
                int amount = source.options.get(best).amount;
                source.left = Math.max(0, amount - need);
                need -= amount;
            }
        }
        if (need > 0) {
            return null;
        }
        List<Step> steps = new ArrayList<>();
        for (Source source : sources) {
            if (source.chosen != null) {
                steps.add(new Step(source.options.get(source.chosen).ability, source.chosen));
            }
        }
        return steps;
    }

    private int candidates(Set<ManaType> pip) {
        int count = 0;
        for (Source source : sources) {
            for (ManaType type : pip) {
                if (source.options.containsKey(type)) {
                    count++;
                    break;
                }
            }
        }
        return count;
    }

    /** Pays pips[index..] from leftover mana of sources already tapped, else from untapped sources in order. */
    private boolean assign(int index) {
        if (++nodes > NODE_LIMIT) {
            return false;
        }
        if (index == pips.size()) {
            return true;
        }
        Set<ManaType> pip = pips.get(index);
        Set<ManaType> leftoverTried = EnumSet.noneOf(ManaType.class);
        for (Source source : sources) {
            if (source.chosen != null && source.left > 0 && pip.contains(source.chosen) && leftoverTried.add(source.chosen)) {
                source.left--;
                if (assign(index + 1)) {
                    return true;
                }
                source.left++;
            }
        }
        Set<String> tried = new HashSet<>();
        for (Source source : sources) {
            if (source.chosen != null || !tried.add(source.signature())) {
                continue; // identical untapped sources would only repeat the same search
            }
            for (ManaType type : pip) {
                Option option = source.options.get(type);
                if (option == null) {
                    continue;
                }
                source.chosen = type;
                source.left = option.amount - 1;
                if (assign(index + 1)) {
                    return true;
                }
                source.chosen = null;
                source.left = 0;
            }
        }
        return false;
    }
}
