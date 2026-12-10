package mage.cards.r;

import mage.abilities.Ability;
import mage.abilities.Mode;
import mage.abilities.effects.OneShotEffect;
import mage.abilities.effects.common.continuous.GainControlTargetEffect;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.constants.CardType;
import mage.constants.Duration;
import mage.constants.Outcome;
import mage.filter.StaticFilters;
import mage.game.Game;
import mage.game.permanent.Permanent;
import mage.players.Player;
import mage.target.TargetPermanent;
import mage.target.common.TargetOpponent;
import mage.target.targetpointer.FixedTarget;

import java.util.UUID;

/**
 * @author Claude
 */
public final class RulesOfAcquisition extends CardImpl {

    public RulesOfAcquisition(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.SORCERY}, "{3}{U}{U}");

        // Choose one --
        // * Follow the 3rd Rule -- Gain control of target nonland permanent an opponent controls. That opponent draws three cards.
        this.getSpellAbility().addEffect(new RulesOfAcquisitionGainControlEffect());
        this.getSpellAbility().addTarget(new TargetPermanent(StaticFilters.FILTER_OPPONENTS_PERMANENT_NON_LAND));
        this.getSpellAbility().withFirstModeFlavorWord("Follow the 3rd Rule");

        // * Follow the 98th Rule -- Target opponent gains control of target nonland permanent you control. If they do, you draw three cards.
        Mode mode = new Mode(new RulesOfAcquisitionGiveControlEffect());
        mode.addTarget(new TargetOpponent());
        mode.addTarget(new TargetPermanent(StaticFilters.FILTER_CONTROLLED_PERMANENT_NON_LAND));
        this.getSpellAbility().addMode(mode.withFlavorWord("Follow the 98th Rule"));
    }

    private RulesOfAcquisition(final RulesOfAcquisition card) {
        super(card);
    }

    @Override
    public RulesOfAcquisition copy() {
        return new RulesOfAcquisition(this);
    }
}

class RulesOfAcquisitionGainControlEffect extends OneShotEffect {

    RulesOfAcquisitionGainControlEffect() {
        super(Outcome.GainControl);
        staticText = "gain control of target nonland permanent an opponent controls. That opponent draws three cards";
    }

    private RulesOfAcquisitionGainControlEffect(final RulesOfAcquisitionGainControlEffect effect) {
        super(effect);
    }

    @Override
    public RulesOfAcquisitionGainControlEffect copy() {
        return new RulesOfAcquisitionGainControlEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Permanent permanent = game.getPermanent(getTargetPointer().getFirst(game, source));
        if (permanent == null) {
            return false;
        }
        Player opponent = game.getPlayer(permanent.getControllerId());
        game.addEffect(new GainControlTargetEffect(Duration.Custom, true)
                .setTargetPointer(new FixedTarget(permanent, game)), source);
        game.processAction();
        if (opponent != null) {
            opponent.drawCards(3, source, game);
        }
        return true;
    }
}

class RulesOfAcquisitionGiveControlEffect extends OneShotEffect {

    RulesOfAcquisitionGiveControlEffect() {
        super(Outcome.Benefit);
        staticText = "target opponent gains control of target nonland permanent you control. "
                + "If they do, you draw three cards";
    }

    private RulesOfAcquisitionGiveControlEffect(final RulesOfAcquisitionGiveControlEffect effect) {
        super(effect);
    }

    @Override
    public RulesOfAcquisitionGiveControlEffect copy() {
        return new RulesOfAcquisitionGiveControlEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player controller = game.getPlayer(source.getControllerId());
        Player opponent = game.getPlayer(source.getTargets().get(0).getFirstTarget());
        Permanent permanent = game.getPermanent(source.getTargets().get(1).getFirstTarget());
        if (controller == null || opponent == null || permanent == null) {
            return false;
        }
        game.addEffect(new GainControlTargetEffect(Duration.Custom, true, opponent.getId())
                .setTargetPointer(new FixedTarget(permanent, game)), source);
        game.processAction();
        Permanent permanentAfter = game.getPermanent(permanent.getId());
        if (permanentAfter != null && permanentAfter.isControlledBy(opponent.getId())) {
            controller.drawCards(3, source, game);
        }
        return true;
    }
}
