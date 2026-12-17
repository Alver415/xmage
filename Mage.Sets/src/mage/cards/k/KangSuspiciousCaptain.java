package mage.cards.k;

import mage.MageInt;
import mage.abilities.Ability;
import mage.abilities.TriggeredAbilityImpl;
import mage.abilities.common.EntersBattlefieldTriggeredAbility;
import mage.abilities.effects.ContinuousEffectImpl;
import mage.abilities.effects.common.counter.AddCountersTargetEffect;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.constants.CardType;
import mage.constants.Duration;
import mage.constants.Layer;
import mage.constants.Outcome;
import mage.constants.SubLayer;
import mage.constants.SubType;
import mage.constants.SuperType;
import mage.constants.Zone;
import mage.counters.CounterType;
import mage.filter.StaticFilters;
import mage.game.Game;
import mage.game.events.GameEvent;
import mage.game.permanent.Permanent;
import mage.target.TargetPermanent;
import mage.target.common.TargetControlledCreaturePermanent;

import java.util.UUID;

/**
 * @author Claude
 */
public final class KangSuspiciousCaptain extends CardImpl {

    public KangSuspiciousCaptain(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.CREATURE}, "{3}{R}");

        this.supertype.add(SuperType.LEGENDARY);
        this.subtype.add(SubType.KLINGON);
        this.subtype.add(SubType.WARRIOR);
        this.subtype.add(SubType.OFFICER);
        this.power = new MageInt(4);
        this.toughness = new MageInt(4);

        // When Kang enters, choose target creature an opponent controls. Kang and that creature are goaded for as long as you control Kang.
        Ability ability = new EntersBattlefieldTriggeredAbility(new KangSuspiciousCaptainGoadEffect());
        ability.addTarget(new TargetPermanent(StaticFilters.FILTER_OPPONENTS_PERMANENT_CREATURE));
        this.addAbility(ability);

        // Whenever one or more goaded creatures attack, put a +1/+1 counter on target creature you control.
        this.addAbility(new KangSuspiciousCaptainTriggeredAbility());
    }

    private KangSuspiciousCaptain(final KangSuspiciousCaptain card) {
        super(card);
    }

    @Override
    public KangSuspiciousCaptain copy() {
        return new KangSuspiciousCaptain(this);
    }
}

class KangSuspiciousCaptainGoadEffect extends ContinuousEffectImpl {

    KangSuspiciousCaptainGoadEffect() {
        super(Duration.WhileControlled, Layer.RulesEffects, SubLayer.NA, Outcome.Detriment);
        staticText = "choose target creature an opponent controls. {this} and that creature are goaded " +
                "for as long as you control {this}";
    }

    private KangSuspiciousCaptainGoadEffect(final KangSuspiciousCaptainGoadEffect effect) {
        super(effect);
    }

    @Override
    public KangSuspiciousCaptainGoadEffect copy() {
        return new KangSuspiciousCaptainGoadEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Permanent sourcePermanent = source.getSourcePermanentIfItStillExists(game);
        if (sourcePermanent == null) {
            discard();
            return false;
        }
        sourcePermanent.addGoadingPlayer(source.getControllerId());
        Permanent permanent = game.getPermanent(getTargetPointer().getFirst(game, source));
        if (permanent != null) {
            permanent.addGoadingPlayer(source.getControllerId());
        }
        return true;
    }
}

class KangSuspiciousCaptainTriggeredAbility extends TriggeredAbilityImpl {

    KangSuspiciousCaptainTriggeredAbility() {
        super(Zone.BATTLEFIELD, new AddCountersTargetEffect(CounterType.P1P1.createInstance()));
        this.addTarget(new TargetControlledCreaturePermanent());
        setTriggerPhrase("Whenever one or more goaded creatures attack, ");
    }

    private KangSuspiciousCaptainTriggeredAbility(final KangSuspiciousCaptainTriggeredAbility ability) {
        super(ability);
    }

    @Override
    public KangSuspiciousCaptainTriggeredAbility copy() {
        return new KangSuspiciousCaptainTriggeredAbility(this);
    }

    @Override
    public boolean checkEventType(GameEvent event, Game game) {
        return event.getType() == GameEvent.EventType.DECLARED_ATTACKERS;
    }

    @Override
    public boolean checkTrigger(GameEvent event, Game game) {
        return game
                .getCombat()
                .getAttackers()
                .stream()
                .map(game::getPermanent)
                .anyMatch(permanent -> permanent != null && !permanent.getGoadingPlayers().isEmpty());
    }
}
