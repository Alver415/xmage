package mage.cards.u;

import mage.abilities.Ability;
import mage.abilities.DelayedTriggeredAbility;
import mage.abilities.common.LandfallAbility;
import mage.abilities.common.delayed.AtTheBeginOfNextEndStepDelayedTriggeredAbility;
import mage.abilities.common.delayed.ReflexiveTriggeredAbility;
import mage.abilities.effects.ContinuousEffect;
import mage.abilities.effects.OneShotEffect;
import mage.abilities.effects.common.DrawCardSourceControllerEffect;
import mage.abilities.effects.common.continuous.GainAbilityTargetEffect;
import mage.abilities.keyword.FlyingAbility;
import mage.abilities.keyword.HasteAbility;
import mage.abilities.keyword.StationAbility;
import mage.abilities.keyword.StationLevelAbility;
import mage.cards.Card;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.constants.CardType;
import mage.constants.Duration;
import mage.constants.Outcome;
import mage.constants.SubType;
import mage.constants.SuperType;
import mage.constants.Zone;
import mage.filter.StaticFilters;
import mage.game.Game;
import mage.game.permanent.Permanent;
import mage.players.Player;
import mage.target.TargetCard;
import mage.target.common.TargetCardInHand;
import mage.target.targetpointer.FixedTarget;

import java.util.UUID;

/**
 * @author Claude
 */
public final class USSFarragutBoldExplorer extends CardImpl {

    public USSFarragutBoldExplorer(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.ARTIFACT}, "{6}");

        this.supertype.add(SuperType.LEGENDARY);
        this.subtype.add(SubType.SPACECRAFT);

        // Landfall -- Whenever a land you control enters, you may put a creature card from your hand onto the battlefield. That creature gains haste. At the beginning of the next end step, put it on the bottom of your library. When you do, draw a card.
        this.addAbility(new LandfallAbility(new USSFarragutBoldExplorerEffect()));

        // Station
        this.addAbility(new StationAbility());

        // STATION 7+
        // Flying
        // 4/4
        this.addAbility(new StationLevelAbility(7)
                .withLevelAbility(FlyingAbility.getInstance())
                .withPT(4, 4));
    }

    private USSFarragutBoldExplorer(final USSFarragutBoldExplorer card) {
        super(card);
    }

    @Override
    public USSFarragutBoldExplorer copy() {
        return new USSFarragutBoldExplorer(this);
    }
}

class USSFarragutBoldExplorerEffect extends OneShotEffect {

    USSFarragutBoldExplorerEffect() {
        super(Outcome.PutCreatureInPlay);
        staticText = "you may put a creature card from your hand onto the battlefield. That creature gains haste. " +
                "At the beginning of the next end step, put it on the bottom of your library. When you do, draw a card";
    }

    private USSFarragutBoldExplorerEffect(final USSFarragutBoldExplorerEffect effect) {
        super(effect);
    }

    @Override
    public USSFarragutBoldExplorerEffect copy() {
        return new USSFarragutBoldExplorerEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player controller = game.getPlayer(source.getControllerId());
        if (controller == null) {
            return false;
        }
        TargetCard target = new TargetCardInHand(0, 1, StaticFilters.FILTER_CARD_CREATURE);
        controller.choose(Outcome.PutCreatureInPlay, controller.getHand(), target, source, game);
        Card card = game.getCard(target.getFirstTarget());
        if (card == null) {
            return false;
        }
        controller.moveCards(card, Zone.BATTLEFIELD, source, game);
        Permanent permanent = game.getPermanent(card.getId());
        if (permanent == null) {
            return true;
        }
        ContinuousEffect effect = new GainAbilityTargetEffect(HasteAbility.getInstance(), Duration.Custom);
        effect.setTargetPointer(new FixedTarget(permanent, game));
        game.addEffect(effect, source);
        OneShotEffect bottomEffect = new USSFarragutBoldExplorerBottomEffect();
        bottomEffect.setTargetPointer(new FixedTarget(permanent, game));
        DelayedTriggeredAbility delayedAbility = new AtTheBeginOfNextEndStepDelayedTriggeredAbility(bottomEffect);
        game.addDelayedTriggeredAbility(delayedAbility, source);
        return true;
    }
}

class USSFarragutBoldExplorerBottomEffect extends OneShotEffect {

    USSFarragutBoldExplorerBottomEffect() {
        super(Outcome.Benefit);
        staticText = "put it on the bottom of your library. When you do, draw a card";
    }

    private USSFarragutBoldExplorerBottomEffect(final USSFarragutBoldExplorerBottomEffect effect) {
        super(effect);
    }

    @Override
    public USSFarragutBoldExplorerBottomEffect copy() {
        return new USSFarragutBoldExplorerBottomEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player controller = game.getPlayer(source.getControllerId());
        Permanent permanent = game.getPermanent(getTargetPointer().getFirst(game, source));
        if (controller == null || permanent == null) {
            return false;
        }
        if (!controller.putCardsOnBottomOfLibrary(permanent, game, source)) {
            return false;
        }
        game.fireReflexiveTriggeredAbility(new ReflexiveTriggeredAbility(
                new DrawCardSourceControllerEffect(1), false
        ), source);
        return true;
    }
}
