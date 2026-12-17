package mage.cards.u;

import mage.abilities.Ability;
import mage.abilities.common.EntersBattlefieldOrDiesSourceTriggeredAbility;
import mage.abilities.effects.OneShotEffect;
import mage.abilities.keyword.FlyingAbility;
import mage.abilities.keyword.StationAbility;
import mage.abilities.keyword.StationLevelAbility;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.cards.Cards;
import mage.constants.CardType;
import mage.constants.Outcome;
import mage.constants.SubType;
import mage.constants.SuperType;
import mage.game.Game;
import mage.game.events.GameEvent;
import mage.game.events.ZoneChangeEvent;
import mage.game.permanent.Permanent;
import mage.players.Player;

import java.util.UUID;

/**
 * @author Claude
 */
public final class USSEnterpriseCTimeTossed extends CardImpl {

    public USSEnterpriseCTimeTossed(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.ARTIFACT}, "{5}");

        this.supertype.add(SuperType.LEGENDARY);
        this.subtype.add(SubType.SPACECRAFT);

        // When U.S.S. Enterprise-C enters or dies, you may discard your hand. If you do, draw a card for each card discarded this way.
        this.addAbility(new USSEnterpriseCTimeTossedTriggeredAbility());

        // Station
        this.addAbility(new StationAbility());

        // STATION 3+
        // Flying
        // 6/6
        this.addAbility(new StationLevelAbility(3)
                .withLevelAbility(FlyingAbility.getInstance())
                .withPT(6, 6));
    }

    private USSEnterpriseCTimeTossed(final USSEnterpriseCTimeTossed card) {
        super(card);
    }

    @Override
    public USSEnterpriseCTimeTossed copy() {
        return new USSEnterpriseCTimeTossed(this);
    }
}

class USSEnterpriseCTimeTossedEffect extends OneShotEffect {

    USSEnterpriseCTimeTossedEffect() {
        super(Outcome.DrawCard);
        staticText = "you may discard your hand. If you do, draw a card for each card discarded this way";
    }

    private USSEnterpriseCTimeTossedEffect(final USSEnterpriseCTimeTossedEffect effect) {
        super(effect);
    }

    @Override
    public USSEnterpriseCTimeTossedEffect copy() {
        return new USSEnterpriseCTimeTossedEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player player = game.getPlayer(source.getControllerId());
        if (player == null || player.getHand().isEmpty()
                || !player.chooseUse(Outcome.DrawCard, "Discard your hand?", source, game)) {
            return false;
        }
        Cards discarded = player.discard(player.getHand(), false, source, game);
        if (discarded.size() > 0) {
            player.drawCards(discarded.size(), source, game);
        }
        return true;
    }
}

class USSEnterpriseCTimeTossedTriggeredAbility extends EntersBattlefieldOrDiesSourceTriggeredAbility {

    USSEnterpriseCTimeTossedTriggeredAbility() {
        super(new USSEnterpriseCTimeTossedEffect(), false);
    }

    private USSEnterpriseCTimeTossedTriggeredAbility(final USSEnterpriseCTimeTossedTriggeredAbility ability) {
        super(ability);
    }

    @Override
    public USSEnterpriseCTimeTossedTriggeredAbility copy() {
        return new USSEnterpriseCTimeTossedTriggeredAbility(this);
    }

    @Override
    public boolean checkTrigger(GameEvent event, Game game) {
        if (event.getType() == GameEvent.EventType.ZONE_CHANGE) {
            // "dies" only applies while it's a creature (Spacecraft is a creature only at STATION 3+)
            Permanent permanent = ((ZoneChangeEvent) event).getTarget();
            if (permanent == null || !permanent.isCreature(game)) {
                return false;
            }
        }
        return super.checkTrigger(event, game);
    }
}
