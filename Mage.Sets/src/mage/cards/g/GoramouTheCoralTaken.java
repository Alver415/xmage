package mage.cards.g;

import mage.MageInt;
import mage.abilities.Ability;
import mage.abilities.TriggeredAbilityImpl;
import mage.abilities.common.EntersBattlefieldTriggeredAbility;
import mage.abilities.common.delayed.AtTheBeginOfNextEndStepDelayedTriggeredAbility;
import mage.abilities.effects.OneShotEffect;
import mage.abilities.effects.common.CreateTokenEffect;
import mage.abilities.effects.common.ReturnToBattlefieldUnderYourControlTargetEffect;
import mage.cards.Card;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.cards.Cards;
import mage.cards.CardsImpl;
import mage.constants.CardType;
import mage.constants.Outcome;
import mage.constants.SubType;
import mage.constants.SuperType;
import mage.constants.Zone;
import mage.filter.StaticFilters;
import mage.game.Game;
import mage.game.events.DiscardedCardsEvent;
import mage.game.events.GameEvent;
import mage.game.permanent.token.BloodToken;
import mage.players.Player;
import mage.target.TargetCard;
import mage.target.targetpointer.FixedTarget;
import mage.target.targetpointer.FixedTargets;

import java.util.Set;
import java.util.UUID;

/**
 * @author Claude
 */
public final class GoramouTheCoralTaken extends CardImpl {

    public GoramouTheCoralTaken(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.CREATURE}, "{1}{R}{G}");

        this.supertype.add(SuperType.LEGENDARY);
        this.subtype.add(SubType.SHARK);
        this.power = new MageInt(3);
        this.toughness = new MageInt(4);

        // When Goramou enters, create a Blood token.
        this.addAbility(new EntersBattlefieldTriggeredAbility(new CreateTokenEffect(new BloodToken())));

        // Whenever you discard one or more land cards, you may exile one of them from your graveyard. If you do, put that card onto the battlefield tapped at the beginning of the next end step.
        this.addAbility(new GoramouTheCoralTakenTriggeredAbility());
    }

    private GoramouTheCoralTaken(final GoramouTheCoralTaken card) {
        super(card);
    }

    @Override
    public GoramouTheCoralTaken copy() {
        return new GoramouTheCoralTaken(this);
    }
}

class GoramouTheCoralTakenTriggeredAbility extends TriggeredAbilityImpl {

    GoramouTheCoralTakenTriggeredAbility() {
        super(Zone.BATTLEFIELD, new GoramouTheCoralTakenEffect());
        setTriggerPhrase("Whenever you discard one or more land cards, ");
    }

    private GoramouTheCoralTakenTriggeredAbility(final GoramouTheCoralTakenTriggeredAbility ability) {
        super(ability);
    }

    @Override
    public GoramouTheCoralTakenTriggeredAbility copy() {
        return new GoramouTheCoralTakenTriggeredAbility(this);
    }

    @Override
    public boolean checkEventType(GameEvent event, Game game) {
        return event.getType() == GameEvent.EventType.DISCARDED_CARDS;
    }

    @Override
    public boolean checkTrigger(GameEvent event, Game game) {
        if (!isControlledBy(event.getPlayerId())) {
            return false;
        }
        Set<Card> lands = ((DiscardedCardsEvent) event).getDiscardedCards().getCards(StaticFilters.FILTER_CARD_LAND, game);
        if (lands.isEmpty()) {
            return false;
        }
        this.getEffects().setTargetPointer(new FixedTargets(lands, game));
        return true;
    }
}

class GoramouTheCoralTakenEffect extends OneShotEffect {

    GoramouTheCoralTakenEffect() {
        super(Outcome.PutLandInPlay);
        staticText = "you may exile one of them from your graveyard. If you do, " +
                "put that card onto the battlefield tapped at the beginning of the next end step";
    }

    private GoramouTheCoralTakenEffect(final GoramouTheCoralTakenEffect effect) {
        super(effect);
    }

    @Override
    public GoramouTheCoralTakenEffect copy() {
        return new GoramouTheCoralTakenEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player player = game.getPlayer(source.getControllerId());
        if (player == null) {
            return false;
        }
        Cards cards = new CardsImpl(getTargetPointer().getTargets(game, source));
        cards.retainZone(Zone.GRAVEYARD, game);
        if (cards.isEmpty() || !player.chooseUse(outcome, "Exile one of the discarded land cards?", source, game)) {
            return false;
        }
        TargetCard target = new TargetCard(Zone.GRAVEYARD, StaticFilters.FILTER_CARD_LAND);
        target.withNotTarget(true);
        player.choose(outcome, cards, target, source, game);
        Card card = game.getCard(target.getFirstTarget());
        if (card == null || !player.moveCards(card, Zone.EXILED, source, game)) {
            return false;
        }
        game.addDelayedTriggeredAbility(new AtTheBeginOfNextEndStepDelayedTriggeredAbility(
                new ReturnToBattlefieldUnderYourControlTargetEffect(true, true)
                        .setText("put that card onto the battlefield tapped")
                        .setTargetPointer(new FixedTarget(card.getId(), game))
        ), source);
        return true;
    }
}
