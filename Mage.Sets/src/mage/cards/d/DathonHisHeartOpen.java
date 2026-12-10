package mage.cards.d;

import mage.MageInt;
import mage.abilities.Ability;
import mage.abilities.common.ActivateAsSorceryActivatedAbility;
import mage.abilities.common.SpellCastControllerTriggeredAbility;
import mage.abilities.costs.mana.GenericManaCost;
import mage.abilities.effects.OneShotEffect;
import mage.abilities.effects.common.DamagePlayersEffect;
import mage.abilities.effects.common.DrawCardSourceControllerEffect;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.choices.Choice;
import mage.choices.ChoiceImpl;
import mage.constants.CardType;
import mage.constants.Outcome;
import mage.constants.SetTargetPointer;
import mage.constants.SubType;
import mage.constants.SuperType;
import mage.constants.TargetController;
import mage.counters.CounterType;
import mage.filter.StaticFilters;
import mage.game.Game;
import mage.game.permanent.Permanent;
import mage.game.stack.Spell;
import mage.players.Player;
import mage.target.TargetPermanent;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * @author Claude
 */
public final class DathonHisHeartOpen extends CardImpl {

    public DathonHisHeartOpen(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.CREATURE}, "{G}{U}{R}");

        this.supertype.add(SuperType.LEGENDARY);
        this.subtype.add(SubType.TAMARIAN);
        this.subtype.add(SubType.OFFICER);
        this.power = new MageInt(3);
        this.toughness = new MageInt(3);

        // Whenever you cast an enchantment spell, draw a card. If it's a Saga spell, Dathon deals 2 damage to each opponent.
        Ability ability = new SpellCastControllerTriggeredAbility(
                new DrawCardSourceControllerEffect(1),
                StaticFilters.FILTER_SPELL_AN_ENCHANTMENT, false, SetTargetPointer.SPELL
        );
        ability.addEffect(new DathonHisHeartOpenDamageEffect());
        this.addAbility(ability);

        // {2}: Choose a counter on target enchantment you control. Put another counter of that kind on it. Activate only as a sorcery.
        Ability counterAbility = new ActivateAsSorceryActivatedAbility(
                new DathonHisHeartOpenCounterEffect(), new GenericManaCost(2)
        );
        counterAbility.addTarget(new TargetPermanent(StaticFilters.FILTER_CONTROLLED_PERMANENT_ENCHANTMENT));
        this.addAbility(counterAbility);
    }

    private DathonHisHeartOpen(final DathonHisHeartOpen card) {
        super(card);
    }

    @Override
    public DathonHisHeartOpen copy() {
        return new DathonHisHeartOpen(this);
    }
}

class DathonHisHeartOpenDamageEffect extends OneShotEffect {

    DathonHisHeartOpenDamageEffect() {
        super(Outcome.Damage);
        staticText = "If it's a Saga spell, {this} deals 2 damage to each opponent";
    }

    private DathonHisHeartOpenDamageEffect(final DathonHisHeartOpenDamageEffect effect) {
        super(effect);
    }

    @Override
    public DathonHisHeartOpenDamageEffect copy() {
        return new DathonHisHeartOpenDamageEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Spell spell = game.getSpellOrLKIStack(getTargetPointer().getFirst(game, source));
        if (spell == null || !spell.hasSubtype(SubType.SAGA, game)) {
            return false;
        }
        return new DamagePlayersEffect(2, TargetController.OPPONENT).apply(game, source);
    }
}

class DathonHisHeartOpenCounterEffect extends OneShotEffect {

    DathonHisHeartOpenCounterEffect() {
        super(Outcome.BoostCreature);
        staticText = "choose a counter on target enchantment you control. Put another counter of that kind on it";
    }

    private DathonHisHeartOpenCounterEffect(final DathonHisHeartOpenCounterEffect effect) {
        super(effect);
    }

    @Override
    public DathonHisHeartOpenCounterEffect copy() {
        return new DathonHisHeartOpenCounterEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player player = game.getPlayer(source.getControllerId());
        Permanent permanent = game.getPermanent(getTargetPointer().getFirst(game, source));
        if (player == null || permanent == null) {
            return false;
        }
        Set<String> counterTypes = new LinkedHashSet<>(permanent.getCounters(game).keySet());
        if (counterTypes.isEmpty()) {
            return false;
        }
        String chosenType;
        if (counterTypes.size() == 1) {
            chosenType = counterTypes.iterator().next();
        } else {
            Choice choice = new ChoiceImpl(true);
            choice.setMessage("Choose a kind of counter to put on " + permanent.getLogName());
            choice.setChoices(counterTypes);
            player.choose(outcome, choice, game);
            chosenType = choice.getChoice();
        }
        CounterType counterType = CounterType.findByName(chosenType);
        if (counterType == null) {
            return false;
        }
        return permanent.addCounters(counterType.createInstance(), source, game);
    }
}
