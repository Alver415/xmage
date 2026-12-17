package mage.cards.w;

import mage.MageInt;
import mage.abilities.Ability;
import mage.abilities.common.delayed.AtTheBeginOfNextEndStepDelayedTriggeredAbility;
import mage.abilities.effects.OneShotEffect;
import mage.abilities.effects.common.SacrificeTargetEffect;
import mage.abilities.triggers.BeginningOfCombatTriggeredAbility;
import mage.cards.Card;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.cards.Cards;
import mage.cards.CardsImpl;
import mage.constants.CardType;
import mage.constants.Outcome;
import mage.constants.PutCards;
import mage.constants.SubType;
import mage.constants.SuperType;
import mage.constants.TargetController;
import mage.game.Game;
import mage.game.permanent.Permanent;
import mage.players.Player;
import mage.target.targetpointer.FixedTargets;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * @author Claude
 */
public final class WillRikerFirstInTheField extends CardImpl {

    public WillRikerFirstInTheField(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.CREATURE}, "{3}{R}");

        this.supertype.add(SuperType.LEGENDARY);
        this.subtype.add(SubType.HUMAN);
        this.subtype.add(SubType.OFFICER);
        this.power = new MageInt(4);
        this.toughness = new MageInt(3);

        // At the beginning of combat on your turn, reveal cards from the top of your library until you reveal two land cards. Put those land cards onto the battlefield and the rest on the bottom of your library in a random order. Sacrifice those lands at the beginning of your next end step.
        this.addAbility(new BeginningOfCombatTriggeredAbility(new WillRikerFirstInTheFieldEffect()));
    }

    private WillRikerFirstInTheField(final WillRikerFirstInTheField card) {
        super(card);
    }

    @Override
    public WillRikerFirstInTheField copy() {
        return new WillRikerFirstInTheField(this);
    }
}

class WillRikerFirstInTheFieldEffect extends OneShotEffect {

    WillRikerFirstInTheFieldEffect() {
        super(Outcome.PutLandInPlay);
        staticText = "reveal cards from the top of your library until you reveal two land cards. "
                + "Put those land cards onto the battlefield and the rest on the bottom of your library in a random order. "
                + "Sacrifice those lands at the beginning of your next end step";
    }

    private WillRikerFirstInTheFieldEffect(final WillRikerFirstInTheFieldEffect effect) {
        super(effect);
    }

    @Override
    public WillRikerFirstInTheFieldEffect copy() {
        return new WillRikerFirstInTheFieldEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player controller = game.getPlayer(source.getControllerId());
        if (controller == null || !controller.getLibrary().hasCards()) {
            return false;
        }
        Cards nonlands = new CardsImpl();
        Cards lands = new CardsImpl();
        for (Card card : controller.getLibrary().getCards(game)) {
            if (card.isLand(game)) {
                lands.add(card);
                if (lands.size() == 2) {
                    break;
                }
            } else {
                nonlands.add(card);
            }
        }
        Cards revealed = new CardsImpl(nonlands);
        revealed.addAll(lands);
        controller.revealCards(source, revealed, game);
        PutCards.BATTLEFIELD.moveCards(controller, lands, source, game);
        PutCards.BOTTOM_RANDOM.moveCards(controller, nonlands, source, game);
        List<Permanent> permanents = lands
                .stream()
                .map(game::getPermanent)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        if (!permanents.isEmpty()) {
            game.addDelayedTriggeredAbility(new AtTheBeginOfNextEndStepDelayedTriggeredAbility(
                    new SacrificeTargetEffect("sacrifice those lands")
                            .setTargetPointer(new FixedTargets(permanents, game)),
                    TargetController.YOU
            ), source);
        }
        return true;
    }
}
