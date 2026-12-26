package mage.game;

import mage.abilities.Abilities;
import mage.abilities.Ability;
import mage.abilities.ActivatedAbility;
import mage.abilities.PlayLandAbility;
import mage.abilities.SpellAbility;
import mage.abilities.common.PayMoreToCastAsThoughtItHadFlashAbility;
import mage.abilities.costs.AlternativeCost;
import mage.abilities.costs.AlternativeCostSourceAbility;
import mage.abilities.costs.AlternativeSourceCosts;
import mage.abilities.costs.Cost;
import mage.abilities.costs.OptionalAdditionalCost;
import mage.abilities.costs.OptionalAdditionalSourceCosts;
import mage.abilities.costs.mana.GenericManaCost;
import mage.abilities.costs.mana.ManaCost;
import mage.abilities.costs.mana.ManaCosts;
import mage.abilities.costs.mana.ManaCostsImpl;
import mage.abilities.keyword.KickerAbility;
import mage.abilities.keyword.MadnessAbility;
import mage.abilities.keyword.NinjutsuAbility;
import mage.abilities.keyword.PlotAbility;
import mage.abilities.keyword.SpliceAbility;
import mage.abilities.keyword.WaterbendAbility;
import mage.cards.Card;
import mage.constants.AbilityType;
import mage.constants.AsThoughEffectType;
import mage.constants.SpellAbilityType;
import mage.constants.Zone;
import mage.game.command.CommandObject;
import mage.game.command.Commander;
import mage.players.Player;
import mage.util.CardUtil;
import org.apache.log4j.Logger;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What a player would pay now to use one of their cards in one way, for clients to show: to cast it, to pay more for it
 * as it is cast, or to use an ability it has where it is (cycling, channel). Its mana cost has everything applied that
 * changes it, before any choice is made (X, convoke). It says nothing about whether the card can be used now. See
 * Game.getCastingCosts
 */
public class CastingCost implements Serializable {

    private static final long serialVersionUID = 2L;
    private static final Logger logger = Logger.getLogger(CastingCost.class);

    public enum Kind {
        /**
         * Casting the card itself for its mana cost
         */
        SPELL,
        /**
         * Casting it in another way (overload, evoke), or its other part (an adventure)
         */
        ALTERNATIVE,
        /**
         * What may be paid more as it is cast (kicker), or as another spell is (splice)
         */
        ADDITIONAL,
        /**
         * An ability to activate from where it is (cycling, channel)
         */
        ABILITY,
        /**
         * A special action (suspend, foretell)
         */
        ACTION
    }

    // The keyword a rule starts with, with its number: "Suspend 4", "Kicker", "Splice onto Arcane"
    private static final Pattern KEYWORD = Pattern.compile("([A-Z][A-Za-z'/-]*(?: [A-Za-z'/-]+){0,4}?(?: (?:\\d+|X))?)(?=\\s*(?:\u2014|\\{|$))");
    private static final Pattern MANA = Pattern.compile("[\\s\u2014]*((?:\\{[^}]+})+)?(?:, )?([^.]*).*");

    // Discarding, revealing or exiling the card itself
    private static final Pattern ITSELF = Pattern.compile("[{]this}|this card|ninjutsu card");

    private final Kind kind;
    private final String way;
    private final String printedCost;
    private final String cost;
    private final int change;
    private final String otherCosts;

    private CastingCost(Kind kind, String way, String printedCost, String cost, int change, String otherCosts) {
        this.kind = kind;
        this.way = way;
        this.printedCost = printedCost;
        this.cost = cost;
        this.change = change;
        this.otherCosts = otherCosts;
    }

    private CastingCost(Kind kind, String way, ManaCosts<ManaCost> printed, Ability now, String otherCosts) {
        this(kind, way, text(printed), text(now.getManaCostsToPay()), now.getManaCostsToPay().manaValue() - printed.manaValue(), otherCosts);
    }

    public Kind getKind() {
        return kind;
    }

    /**
     * What this way is called, with its number (Overload, Suspend 4, Adventure); null for the card itself and for an
     * ability without a name
     */
    public String getWay() {
        return way;
    }

    /**
     * The mana cost this way has on the card. Example: {2}{U}
     */
    public String getPrintedCost() {
        return printedCost;
    }

    /**
     * The mana cost now; {0} for nothing
     */
    public String getCost() {
        return cost;
    }

    /**
     * How much more mana (less when negative) than printed
     */
    public int getChange() {
        return change;
    }

    /**
     * What it costs besides mana, but for giving up the card itself; empty for nothing
     */
    public String getOtherCosts() {
        return otherCosts;
    }

    /**
     * Every player's costs: player id -> card id -> the ways to use that card where it is: their hand, the command zone,
     * and what they can cast or activate from their graveyard and from exile
     *
     * @param game a simulation for playable calculations: some cards ask their player otherwise
     */
    static Map<UUID, Map<UUID, List<CastingCost>>> all(Game game) {
        Map<UUID, Map<UUID, List<CastingCost>>> costs = new HashMap<>();
        for (Player player : game.getState().getPlayers().values()) {
            Map<UUID, List<CastingCost>> own = new HashMap<>();
            addAll(own, player.getHand().getCards(game), Zone.HAND, player, game);
            addAll(own, player.getGraveyard().getCards(game), Zone.GRAVEYARD, player, game);
            addAll(own, game.getExile().getCardsOwned(game, player.getId()).stream()
                    // a card another player's effect exiled face down is nobody's to know
                    .filter(card -> !card.isFaceDown(game) || !game.getContinuousEffects()
                            .asThough(card.getId(), AsThoughEffectType.LOOK_AT_FACE_DOWN, null, player.getId(), game).isEmpty())
                    .collect(Collectors.toList()), Zone.EXILED, player, game);
            for (CommandObject object : game.getState().getCommand()) {
                Card card = object instanceof Commander ? game.getCard(object.getSourceId()) : null;
                if (card != null && player.getId().equals(object.getControllerId())) {
                    add(own, card, object.getAbilities(), Zone.COMMAND, player, game);
                }
            }
            costs.put(player.getId(), own);
        }
        return costs;
    }

    private static void addAll(Map<UUID, List<CastingCost>> costs, Collection<Card> cards, Zone zone, Player player, Game game) {
        for (Card card : cards) {
            add(costs, card, card.getAbilities(game), zone, player, game);
        }
    }

    private static void add(Map<UUID, List<CastingCost>> costs, Card card, Abilities<Ability> abilities, Zone zone, Player player, Game game) {
        try {
            List<CastingCost> ways = of(card, abilities, zone, player, game);
            if (!ways.isEmpty()) {
                costs.put(card.getId(), ways);
            }
        } catch (RuntimeException e) {
            // one card's trouble must not hide the others' costs
            logger.warn("Unable to tell what " + card.getName() + " costs", e);
        }
    }

    static List<CastingCost> of(Card card, Abilities<Ability> abilities, Zone zone, Player player, Game game) {
        // the same way can be there more than once: the first one counts
        Map<String, CastingCost> ways = new LinkedHashMap<>();
        SpellAbility regular = null;
        for (Ability ability : abilities) {
            if (ability instanceof SpellAbility && isCastable((SpellAbility) ability, card, zone)) {
                SpellAbility spell = (SpellAbility) ability;
                String way = wayOf(spell, card);
                if (way == null) {
                    regular = spell;
                }
                // no mana cost at all: it can't be cast this way
                if (!spell.getManaCosts().isEmpty()) {
                    Ability copy = modified(spell, spell.getManaCosts(), player, game);
                    boolean other = spell.getSpellAbilityType() == SpellAbilityType.BASE_ALTERNATE;
                    put(ways, new CastingCost(way == null ? Kind.SPELL : Kind.ALTERNATIVE, way, spell.getManaCosts(), copy,
                            other ? joined(copy.getCosts()) : ""));
                }
            } else if (isUsable(ability, zone)) {
                put(ways, new CastingCost(ability.getAbilityType() == AbilityType.SPECIAL_ACTION ? Kind.ACTION : Kind.ABILITY,
                        keyword(ability.addRulePrefix(ability.getRule())), ability.getManaCosts(), modified(ability, ability.getManaCosts(), player, game), joined(ability.getCosts())));
            }
        }
        if (zone == Zone.HAND || zone == Zone.COMMAND) {
            if (regular != null) {
                addAlternatives(ways, abilities.stream(), regular, player, game);
                addAlternatives(ways, player.getAlternativeSourceCosts().stream(), regular, player, game);
            }
            for (Ability ability : abilities) {
                addFromRule(ways, ability, zone);
            }
        }
        List<CastingCost> list = new ArrayList<>(ways.values());
        list.sort(Comparator.comparing(CastingCost::getKind));
        return list;
    }

    private static void addAlternatives(Map<String, CastingCost> ways, Stream<?> sources, SpellAbility regular, Player player, Game game) {
        sources.filter(source -> source instanceof AlternativeSourceCosts && source instanceof Ability)
                .filter(source -> ((AlternativeSourceCosts) source).isAvailable(regular, game))
                .forEach(source -> {
                    Collection<Cost> costs = ((Ability) source).getCosts();
                    if (source instanceof AlternativeCostSourceAbility && ((AlternativeCostSourceAbility) source).getDynamicCost() != null) {
                        SpellAbility copy = regular.copy();
                        copy.setControllerId(player.getId());
                        costs = new ArrayList<>();
                        costs.add(((AlternativeCostSourceAbility) source).getDynamicCost().getCost(copy, game));
                    }
                    // Evoke is one cost made of others
                    Object whole = ((Ability) source).getCosts();
                    String way = whole instanceof AlternativeCost ? ((AlternativeCost) whole).getName() : null;
                    ManaCosts<ManaCost> mana = new ManaCostsImpl<>();
                    List<Cost> others = new ArrayList<>();
                    for (Cost cost : costs) {
                        way = way == null && cost instanceof AlternativeCost ? ((AlternativeCost) cost).getName() : way;
                        split(cost, mana, others);
                    }
                    if (way == null || way.isEmpty()) {
                        way = mana.isEmpty() && others.isEmpty() ? "Free" : "Alternative cost";
                    }
                    put(ways, new CastingCost(Kind.ALTERNATIVE, CardUtil.getTextWithFirstCharUpperCase(way), mana,
                            modified(regular, mana, player, game), joined(others)));
                });
    }

    private static void split(Cost cost, ManaCosts<ManaCost> mana, List<Cost> others) {
        if (cost instanceof ManaCost) {
            mana.add((ManaCost) cost.copy());
        } else if (cost instanceof Collection) {
            for (Object part : (Collection<?>) cost) {
                split((Cost) part, mana, others);
            }
        } else if (cost != null) {
            others.add(cost);
        }
    }

    /**
     * Costs that are not of an ability to use now, as the card's rules tell them
     */
    private static void addFromRule(Map<String, CastingCost> ways, Ability ability, Zone zone) {
        if (ability instanceof KickerAbility) {
            String name = keyword(ability.getRule());
            for (OptionalAdditionalCost cost : ((KickerAbility) ability).getKickerCosts()) {
                addText(ways, Kind.ADDITIONAL, name == null ? "Additional cost" : name, cost.getText(true));
            }
        } else if (ability instanceof WaterbendAbility) {
            String rule = plain(ability.getRule());
            addText(ways, Kind.ADDITIONAL, "Waterbend", rule.substring(Math.max(0, rule.indexOf('{'))));
        } else if (ability instanceof OptionalAdditionalSourceCosts || ability instanceof SpliceAbility && zone == Zone.HAND) {
            addText(ways, Kind.ADDITIONAL, keyword(ability.getRule()), null, ability.getRule());
        } else if (ability instanceof MadnessAbility && zone == Zone.HAND) {
            addText(ways, Kind.ALTERNATIVE, keyword(ability.getRule()), null, ability.getRule());
        }
    }

    private static void addText(Map<String, CastingCost> ways, Kind kind, String way, String text, String rule) {
        if (way != null) {
            addText(ways, kind, way, plain(rule).substring(way.length()));
        }
    }

    private static void addText(Map<String, CastingCost> ways, Kind kind, String way, String text) {
        Matcher matcher = MANA.matcher(plain(text));
        if (matcher.matches()) {
            String mana = matcher.group(1) == null ? "{0}" : matcher.group(1);
            put(ways, new CastingCost(kind, way, mana, mana, 0, matcher.group(2).trim()));
        }
    }

    private static void put(Map<String, CastingCost> ways, CastingCost cost) {
        ways.putIfAbsent(cost.kind + " " + cost.way + (cost.way == null || cost.kind == Kind.ADDITIONAL ? cost.printedCost : ""), cost);
    }

    private static boolean isUsable(Ability ability, Zone zone) {
        if (!(ability instanceof ActivatedAbility) || ability instanceof SpellAbility || ability instanceof PlayLandAbility) {
            return false;
        }
        // these check where the card is themselves
        return ability.getZone() == zone
                || ability instanceof PlotAbility && zone == Zone.HAND
                || ability instanceof NinjutsuAbility && ability.getZone() == Zone.ALL && (zone == Zone.HAND || zone == Zone.COMMAND);
    }

    private static boolean isAftermath(Card card) {
        return card.getSpellAbility() != null && card.getSpellAbility().getSpellAbilityType() == SpellAbilityType.SPLIT_AFTERMATH;
    }

    private static boolean isCastable(SpellAbility ability, Card card, Zone zone) {
        // the aftermath half says it is cast from hand, but can be from the graveyard only
        boolean aftermath = ability.getSpellAbilityType() == SpellAbilityType.SPLIT_RIGHT && isAftermath(card);
        if (aftermath ? zone != Zone.GRAVEYARD : !ability.getZone().match(zone)) {
            return false;
        }
        switch (ability.getSpellAbilityType()) {
            case BASE:
            case BASE_ALTERNATE:
            case SPLIT_LEFT:
            case SPLIT_RIGHT:
            case SPLIT_FUSED:
            case MODAL_LEFT:
            case MODAL_RIGHT:
            case TRANSFORMED_LEFT:
            case ADVENTURE_SPELL:
            case OMEN_SPELL:
            case VENGEANCE_SPELL:
                return true;
            default:
                return false;
        }
    }

    private static String wayOf(SpellAbility ability, Card card) {
        String name = Objects.toString(ability.getCardName(), "");
        switch (ability.getSpellAbilityType()) {
            case SPLIT_LEFT:
                return "Left half";
            case SPLIT_RIGHT:
                return isAftermath(card) ? "Aftermath" : "Right half";
            case SPLIT_FUSED:
                return "Fuse";
            case MODAL_RIGHT:
                return "Back face";
            case ADVENTURE_SPELL:
                return "Adventure";
            case OMEN_SPELL:
                return "Omen";
            case VENGEANCE_SPELL:
                return "Vengeance";
            case BASE_ALTERNATE:
                if (ability instanceof PayMoreToCastAsThoughtItHadFlashAbility) {
                    return "Flash";
                }
                // Overload names its spell "Cyclonic Rift with overload", flashback has its name in the rule only
                int with = name.lastIndexOf(" with ");
                String keyword = with >= 0 ? name.substring(with + 6) : keyword(ability.getRule());
                return keyword == null ? "Alternative cost" : CardUtil.getTextWithFirstCharUpperCase(keyword);
            default:
                // prototype is one with its cost for its rule
                return ability.getClass() == SpellAbility.class ? null : keyword(ability.getRule());
        }
    }

    /**
     * A copy of the ability that costs {@code mana}, with the effects that change costs applied (see PlayerImpl.canPlay)
     */
    private static Ability modified(Ability ability, ManaCosts<ManaCost> mana, Player player, Game game) {
        Ability copy = ability.copy();
        copy.setControllerId(player.getId());
        copy.clearManaCostsToPay();
        copy.addManaCostsToPay(mana.copy());
        copy.adjustX(game);
        game.getContinuousEffects().costModification(copy, game);
        return copy;
    }

    private static String plain(String rule) {
        return rule.replaceAll("<i>\\(.*?\\)</i>", "").replaceAll("</?i>", "").replace("&mdash;", "\u2014").replace("{this}", "this").trim();
    }

    private static String keyword(String rule) {
        Matcher matcher = KEYWORD.matcher(plain(rule));
        return matcher.lookingAt() ? matcher.group(1) : null;
    }

    private static String joined(Collection<Cost> costs) {
        return costs.stream()
                .map(Cost::getText)
                .filter(text -> text != null && !text.isEmpty() && !ITSELF.matcher(text).find())
                .collect(Collectors.joining(", "));
    }

    /**
     * A tax is a part of its own at the end ({1}{G}{2}): one generic part, before the colors
     */
    private static String text(ManaCosts<ManaCost> costs) {
        int generic = 0;
        List<String> parts = new ArrayList<>();
        for (ManaCost cost : costs) {
            if (cost instanceof GenericManaCost) {
                generic += cost.manaValue();
            } else {
                parts.add(cost.getText());
            }
        }
        if (generic > 0 || parts.isEmpty()) {
            int x = (int) parts.stream().filter(part -> part.contains("X")).count();
            parts.add(x, "{" + generic + "}");
        }
        return String.join("", parts);
    }
}
