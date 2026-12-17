package mage.cards.a;

import mage.MageInt;
import mage.abilities.Ability;
import mage.abilities.common.SimpleActivatedAbility;
import mage.abilities.costs.common.TapSourceCost;
import mage.abilities.effects.OneShotEffect;
import mage.abilities.keyword.HasteAbility;
import mage.abilities.keyword.VigilanceAbility;
import mage.cards.Card;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.cards.CardsImpl;
import mage.constants.CardType;
import mage.constants.Outcome;
import mage.constants.SubType;
import mage.constants.SuperType;
import mage.game.Game;
import mage.players.Player;
import mage.util.RandomUtil;

import java.util.UUID;

/**
 * @author Claude
 */
public final class AlexanderShipsFool extends CardImpl {

    public AlexanderShipsFool(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.CREATURE}, "{3}{R}{W}");

        this.supertype.add(SuperType.LEGENDARY);
        this.subtype.add(SubType.KLINGON);
        this.subtype.add(SubType.HUMAN);
        this.power = new MageInt(3);
        this.toughness = new MageInt(5);

        // Vigilance, haste
        this.addAbility(VigilanceAbility.getInstance());
        this.addAbility(HasteAbility.getInstance());

        // {T}: Each player reveals the top card of their library, then draws a card. Alexander deals X damage to a random opponent, where X is the greatest mana value among cards revealed this way.
        this.addAbility(new SimpleActivatedAbility(new AlexanderShipsFoolEffect(), new TapSourceCost()));
    }

    private AlexanderShipsFool(final AlexanderShipsFool card) {
        super(card);
    }

    @Override
    public AlexanderShipsFool copy() {
        return new AlexanderShipsFool(this);
    }
}

class AlexanderShipsFoolEffect extends OneShotEffect {

    AlexanderShipsFoolEffect() {
        super(Outcome.Damage);
        staticText = "each player reveals the top card of their library, then draws a card. " +
                "{this} deals X damage to a random opponent, where X is the greatest mana value " +
                "among cards revealed this way";
    }

    private AlexanderShipsFoolEffect(final AlexanderShipsFoolEffect effect) {
        super(effect);
    }

    @Override
    public AlexanderShipsFoolEffect copy() {
        return new AlexanderShipsFoolEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player controller = game.getPlayer(source.getControllerId());
        if (controller == null) {
            return false;
        }
        int maxManaValue = 0;
        for (UUID playerId : game.getState().getPlayersInRange(controller.getId(), game)) {
            Player player = game.getPlayer(playerId);
            if (player == null) {
                continue;
            }
            Card card = player.getLibrary().getFromTop(game);
            if (card == null) {
                continue;
            }
            player.revealCards(source, " (" + player.getName() + ')', new CardsImpl(card), game);
            maxManaValue = Math.max(maxManaValue, card.getManaValue());
        }
        for (UUID playerId : game.getState().getPlayersInRange(controller.getId(), game)) {
            Player player = game.getPlayer(playerId);
            if (player != null) {
                player.drawCards(1, source, game);
            }
        }
        if (maxManaValue < 1) {
            return true;
        }
        Player opponent = game.getPlayer(RandomUtil.randomFromCollection(game.getOpponents(controller.getId())));
        if (opponent != null) {
            opponent.damage(maxManaValue, source.getSourceId(), source, game);
        }
        return true;
    }
}
