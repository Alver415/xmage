package mage.cards.u;

import mage.ObjectColor;
import mage.abilities.Ability;
import mage.abilities.condition.common.KickedCondition;
import mage.abilities.effects.OneShotEffect;
import mage.abilities.effects.common.PreventAllDamageByAllPermanentsEffect;
import mage.abilities.keyword.KickerAbility;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.constants.CardType;
import mage.constants.Duration;
import mage.constants.Outcome;
import mage.filter.FilterPermanent;
import mage.filter.predicate.Predicates;
import mage.filter.predicate.mageobject.ColorPredicate;
import mage.game.Game;

import java.util.UUID;

/**
 * @author Claude
 */
public final class Undergrowth extends CardImpl {

    public Undergrowth(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.INSTANT}, "{G}");

        // As an additional cost to cast Undergrowth, you may pay {2}{R}.
        this.addAbility(new UndergrowthAdditionalCostAbility());

        // Prevent all combat damage that would be dealt this turn. If its additional cost was paid, Undergrowth doesn't affect combat damage that would be dealt by red creatures.
        this.getSpellAbility().addEffect(new UndergrowthEffect());
    }

    private Undergrowth(final Undergrowth card) {
        super(card);
    }

    @Override
    public Undergrowth copy() {
        return new Undergrowth(this);
    }
}

/**
 * Optional additional mana cost, implemented as a kicker with the printed wording.
 */
class UndergrowthAdditionalCostAbility extends KickerAbility {

    UndergrowthAdditionalCostAbility() {
        super("{2}{R}");
    }

    private UndergrowthAdditionalCostAbility(final UndergrowthAdditionalCostAbility ability) {
        super(ability);
    }

    @Override
    public UndergrowthAdditionalCostAbility copy() {
        return new UndergrowthAdditionalCostAbility(this);
    }

    @Override
    public String getRule() {
        return "As an additional cost to cast this spell, you may pay {2}{R}.";
    }
}

class UndergrowthEffect extends OneShotEffect {

    private static final FilterPermanent filter = new FilterPermanent("nonred creatures");

    static {
        filter.add(Predicates.not(new ColorPredicate(ObjectColor.RED)));
    }

    UndergrowthEffect() {
        super(Outcome.PreventDamage);
        staticText = "prevent all combat damage that would be dealt this turn. If its additional cost was paid, " +
                "{this} doesn't affect combat damage that would be dealt by red creatures";
    }

    private UndergrowthEffect(final UndergrowthEffect effect) {
        super(effect);
    }

    @Override
    public UndergrowthEffect copy() {
        return new UndergrowthEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        game.addEffect(new PreventAllDamageByAllPermanentsEffect(
                KickedCondition.ONCE.apply(game, source) ? filter : null, Duration.EndOfTurn, true
        ), source);
        return true;
    }
}
