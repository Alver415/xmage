package mage.cards.t;

import mage.abilities.DelayedTriggeredAbility;
import mage.abilities.common.SagaAbility;
import mage.abilities.costs.common.ExileFromHandCost;
import mage.abilities.effects.common.CreateDelayedTriggeredAbilityEffect;
import mage.abilities.effects.common.DamageTargetEffect;
import mage.abilities.effects.common.DoIfCostPaid;
import mage.abilities.effects.common.DrawCardSourceControllerEffect;
import mage.abilities.effects.common.SacrificeOpponentsEffect;
import mage.abilities.effects.common.UntapTargetEffect;
import mage.abilities.effects.common.continuous.GainAbilityTargetEffect;
import mage.abilities.effects.common.continuous.GainControlTargetEffect;
import mage.abilities.keyword.HasteAbility;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.constants.CardType;
import mage.constants.Duration;
import mage.constants.SagaChapter;
import mage.constants.SubType;
import mage.filter.FilterPermanent;
import mage.filter.predicate.permanent.TokenPredicate;
import mage.game.Game;
import mage.game.events.GameEvent;
import mage.target.common.TargetCardInHand;
import mage.target.common.TargetOpponentsCreaturePermanent;

import java.util.UUID;

/**
 * @author Claude
 */
public final class TheWrathOfKhan extends CardImpl {

    private static final FilterPermanent filter = new FilterPermanent("nontoken permanent");

    static {
        filter.add(TokenPredicate.FALSE);
    }

    public TheWrathOfKhan(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.ENCHANTMENT}, "{2}{R}");

        this.subtype.add(SubType.SAGA);

        // (As this Saga enters and after your draw step, add a lore counter. Sacrifice after III.)
        SagaAbility sagaAbility = new SagaAbility(this);

        // I -- This Saga deals 4 damage to target creature an opponent controls. At the beginning of the next combat this turn, gain control of that creature until end of turn. Untap it. It gains haste until end of turn.
        sagaAbility.addChapterEffect(this, SagaChapter.CHAPTER_I, ability -> {
            ability.addEffect(new DamageTargetEffect(4)
                    .setText("this Saga deals 4 damage to target creature an opponent controls"));
            ability.addEffect(new CreateDelayedTriggeredAbilityEffect(new TheWrathOfKhanDelayedTriggeredAbility())
                    .setText("At the beginning of the next combat this turn, gain control of that creature "
                            + "until end of turn. Untap it. It gains haste until end of turn"));
            ability.addTarget(new TargetOpponentsCreaturePermanent());
        });

        // II -- You may exile a card from your hand. If you do, draw a card.
        sagaAbility.addChapterEffect(
                this, SagaChapter.CHAPTER_II,
                new DoIfCostPaid(
                        new DrawCardSourceControllerEffect(1),
                        new ExileFromHandCost(new TargetCardInHand())
                )
        );

        // III -- Each opponent sacrifices a nontoken permanent of their choice.
        sagaAbility.addChapterEffect(this, SagaChapter.CHAPTER_III, new SacrificeOpponentsEffect(filter));

        this.addAbility(sagaAbility);
    }

    private TheWrathOfKhan(final TheWrathOfKhan card) {
        super(card);
    }

    @Override
    public TheWrathOfKhan copy() {
        return new TheWrathOfKhan(this);
    }
}

class TheWrathOfKhanDelayedTriggeredAbility extends DelayedTriggeredAbility {

    TheWrathOfKhanDelayedTriggeredAbility() {
        super(new GainControlTargetEffect(Duration.EndOfTurn), Duration.EndOfTurn, true);
        this.addEffect(new UntapTargetEffect().setText("untap it"));
        this.addEffect(new GainAbilityTargetEffect(HasteAbility.getInstance(), Duration.EndOfTurn)
                .setText("it gains haste until end of turn"));
        setTriggerPhrase("At the beginning of the next combat this turn, ");
    }

    private TheWrathOfKhanDelayedTriggeredAbility(final TheWrathOfKhanDelayedTriggeredAbility ability) {
        super(ability);
    }

    @Override
    public TheWrathOfKhanDelayedTriggeredAbility copy() {
        return new TheWrathOfKhanDelayedTriggeredAbility(this);
    }

    @Override
    public boolean checkEventType(GameEvent event, Game game) {
        return event.getType() == GameEvent.EventType.COMBAT_PHASE_PRE;
    }

    @Override
    public boolean checkTrigger(GameEvent event, Game game) {
        return true;
    }
}
