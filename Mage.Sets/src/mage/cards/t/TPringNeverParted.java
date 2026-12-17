package mage.cards.t;

import mage.MageInt;
import mage.MageObjectReference;
import mage.abilities.Ability;
import mage.abilities.DelayedTriggeredAbility;
import mage.abilities.common.EntersBattlefieldTriggeredAbility;
import mage.abilities.effects.OneShotEffect;
import mage.abilities.effects.common.DrawCardSourceControllerEffect;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.constants.CardType;
import mage.constants.Duration;
import mage.constants.Outcome;
import mage.constants.SubType;
import mage.constants.SuperType;
import mage.filter.StaticFilters;
import mage.game.Game;
import mage.game.events.GameEvent;
import mage.game.events.ZoneChangeEvent;
import mage.game.permanent.Permanent;
import mage.players.Player;
import mage.target.TargetPermanent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * @author Claude
 */
public final class TPringNeverParted extends CardImpl {

    public TPringNeverParted(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.CREATURE}, "{3}{G}{U}");

        this.supertype.add(SuperType.LEGENDARY);
        this.subtype.add(SubType.VULCAN);
        this.subtype.add(SubType.CITIZEN);
        this.power = new MageInt(3);
        this.toughness = new MageInt(3);

        // Kal-if-fee -- When T'Pring enters, choose another target creature you control and target creature an opponent controls. You may have the chosen creatures fight each other. Whenever a creature that fought this way dies this turn, you draw a card.
        Ability ability = new EntersBattlefieldTriggeredAbility(new TPringNeverPartedEffect());
        ability.addTarget(new TargetPermanent(StaticFilters.FILTER_ANOTHER_TARGET_CREATURE_YOU_CONTROL));
        ability.addTarget(new TargetPermanent(StaticFilters.FILTER_OPPONENTS_PERMANENT_CREATURE));
        this.addAbility(ability.withFlavorWord("Kal-if-fee"));
    }

    private TPringNeverParted(final TPringNeverParted card) {
        super(card);
    }

    @Override
    public TPringNeverParted copy() {
        return new TPringNeverParted(this);
    }
}

class TPringNeverPartedEffect extends OneShotEffect {

    TPringNeverPartedEffect() {
        super(Outcome.Benefit);
        staticText = "choose another target creature you control and target creature an opponent controls. " +
                "You may have the chosen creatures fight each other. " +
                "Whenever a creature that fought this way dies this turn, you draw a card";
    }

    private TPringNeverPartedEffect(final TPringNeverPartedEffect effect) {
        super(effect);
    }

    @Override
    public TPringNeverPartedEffect copy() {
        return new TPringNeverPartedEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player controller = game.getPlayer(source.getControllerId());
        Permanent creature = game.getPermanent(source.getTargets().get(0).getFirstTarget());
        Permanent opponentCreature = game.getPermanent(source.getTargets().get(1).getFirstTarget());
        if (controller == null || creature == null || opponentCreature == null
                || !creature.isCreature(game) || !opponentCreature.isCreature(game)
                || !controller.chooseUse(outcome, "Have " + creature.getLogName() + " fight "
                + opponentCreature.getLogName() + "?", source, game)) {
            return false;
        }
        Set<MageObjectReference> fighters = new HashSet<>();
        fighters.add(new MageObjectReference(creature, game));
        fighters.add(new MageObjectReference(opponentCreature, game));
        game.addDelayedTriggeredAbility(new TPringNeverPartedTriggeredAbility(fighters), source);
        creature.fight(opponentCreature, source, game);
        return true;
    }
}

class TPringNeverPartedTriggeredAbility extends DelayedTriggeredAbility {

    private final Set<MageObjectReference> fighters = new HashSet<>();

    TPringNeverPartedTriggeredAbility(Set<MageObjectReference> fighters) {
        super(new DrawCardSourceControllerEffect(1, true), Duration.EndOfTurn, false, false);
        this.fighters.addAll(fighters);
        setTriggerPhrase("Whenever a creature that fought this way dies this turn, ");
    }

    private TPringNeverPartedTriggeredAbility(final TPringNeverPartedTriggeredAbility ability) {
        super(ability);
        this.fighters.addAll(ability.fighters);
    }

    @Override
    public TPringNeverPartedTriggeredAbility copy() {
        return new TPringNeverPartedTriggeredAbility(this);
    }

    @Override
    public boolean checkEventType(GameEvent event, Game game) {
        return event.getType() == GameEvent.EventType.ZONE_CHANGE;
    }

    @Override
    public boolean checkTrigger(GameEvent event, Game game) {
        ZoneChangeEvent zEvent = (ZoneChangeEvent) event;
        return zEvent.isDiesEvent()
                && zEvent.getTarget() != null
                && fighters.stream().anyMatch(mor -> mor.refersTo(zEvent.getTarget(), game));
    }
}
