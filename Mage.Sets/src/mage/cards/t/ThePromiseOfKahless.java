package mage.cards.t;

import mage.abilities.Ability;
import mage.abilities.effects.OneShotEffect;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.cards.Cards;
import mage.cards.CardsImpl;
import mage.constants.CardType;
import mage.constants.Outcome;
import mage.constants.SubType;
import mage.constants.Zone;
import mage.filter.common.FilterControlledPermanent;
import mage.filter.common.FilterCreatureCard;
import mage.filter.predicate.Predicates;
import mage.game.Game;
import mage.game.permanent.Permanent;
import mage.players.Player;
import mage.target.TargetPermanent;
import mage.target.common.TargetSacrifice;

import java.util.UUID;

/**
 * @author Claude
 */
public final class ThePromiseOfKahless extends CardImpl {

    public ThePromiseOfKahless(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.SORCERY}, "{4}{B}");

        // You may sacrifice a Klingon or Warrior. If you do, return all other Klingon and Warrior creature cards from your graveyard to the battlefield.
        this.getSpellAbility().addEffect(new ThePromiseOfKahlessEffect());
    }

    private ThePromiseOfKahless(final ThePromiseOfKahless card) {
        super(card);
    }

    @Override
    public ThePromiseOfKahless copy() {
        return new ThePromiseOfKahless(this);
    }
}

class ThePromiseOfKahlessEffect extends OneShotEffect {

    private static final FilterControlledPermanent filter = new FilterControlledPermanent("a Klingon or Warrior");
    private static final FilterCreatureCard filterCard = new FilterCreatureCard();

    static {
        filter.add(Predicates.or(SubType.KLINGON.getPredicate(), SubType.WARRIOR.getPredicate()));
        filterCard.add(Predicates.or(SubType.KLINGON.getPredicate(), SubType.WARRIOR.getPredicate()));
    }

    ThePromiseOfKahlessEffect() {
        super(Outcome.PutCreatureInPlay);
        staticText = "you may sacrifice a Klingon or Warrior. If you do, return all other Klingon and Warrior " +
                "creature cards from your graveyard to the battlefield";
    }

    private ThePromiseOfKahlessEffect(final ThePromiseOfKahlessEffect effect) {
        super(effect);
    }

    @Override
    public ThePromiseOfKahlessEffect copy() {
        return new ThePromiseOfKahlessEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player controller = game.getPlayer(source.getControllerId());
        if (controller == null) {
            return false;
        }
        TargetPermanent target = new TargetSacrifice(0, 1, filter);
        controller.choose(Outcome.Sacrifice, target, source, game);
        Permanent permanent = game.getPermanent(target.getFirstTarget());
        if (permanent == null || !permanent.sacrifice(source, game)) {
            return false;
        }
        Cards cards = new CardsImpl(controller.getGraveyard().getCards(filterCard, controller.getId(), source, game));
        cards.remove(permanent.getId());
        return controller.moveCards(cards, Zone.BATTLEFIELD, source, game);
    }
}
