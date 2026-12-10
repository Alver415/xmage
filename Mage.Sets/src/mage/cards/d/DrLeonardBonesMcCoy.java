package mage.cards.d;

import mage.MageInt;
import mage.abilities.Ability;
import mage.abilities.Mode;
import mage.abilities.common.EntersBattlefieldTriggeredAbility;
import mage.abilities.common.delayed.AtTheBeginOfNextEndStepDelayedTriggeredAbility;
import mage.abilities.common.delayed.WhenTargetDiesDelayedTriggeredAbility;
import mage.abilities.effects.common.CreateDelayedTriggeredAbilityEffect;
import mage.abilities.effects.common.ReturnFromGraveyardToHandTargetEffect;
import mage.abilities.effects.common.ReturnToBattlefieldUnderOwnerControlWithCounterTargetEffect;
import mage.abilities.keyword.FlashAbility;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.constants.CardType;
import mage.constants.SetTargetPointer;
import mage.constants.SubType;
import mage.constants.SuperType;
import mage.counters.CounterType;
import mage.filter.common.FilterCreaturePermanent;
import mage.filter.common.FilterPermanentCard;
import mage.filter.predicate.Predicates;
import mage.filter.predicate.mageobject.AnotherPredicate;
import mage.target.TargetPermanent;
import mage.target.common.TargetCardInYourGraveyard;

import java.util.UUID;

/**
 * @author Claude
 */
public final class DrLeonardBonesMcCoy extends CardImpl {

    private static final FilterPermanentCard filter = new FilterPermanentCard("non-Doctor permanent card from your graveyard");
    private static final FilterCreaturePermanent filter2 = new FilterCreaturePermanent("other target creature");

    static {
        filter.add(Predicates.not(SubType.DOCTOR.getPredicate()));
        filter2.add(AnotherPredicate.instance);
    }

    public DrLeonardBonesMcCoy(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.CREATURE}, "{1}{G}{G}");

        this.supertype.add(SuperType.LEGENDARY);
        this.subtype.add(SubType.HUMAN);
        this.subtype.add(SubType.DOCTOR);
        this.power = new MageInt(3);
        this.toughness = new MageInt(2);

        // Flash
        this.addAbility(FlashAbility.getInstance());

        // When Dr. McCoy enters, choose one --
        // * Return target non-Doctor permanent card from your graveyard to your hand.
        Ability ability = new EntersBattlefieldTriggeredAbility(new ReturnFromGraveyardToHandTargetEffect());
        ability.addTarget(new TargetCardInYourGraveyard(filter));

        // * Choose up to one other target creature. When it dies this turn, return that card to the battlefield under its owner's control with a +1/+1 counter on it at the beginning of the next end step.
        ability.addMode(new Mode(new CreateDelayedTriggeredAbilityEffect(
                new WhenTargetDiesDelayedTriggeredAbility(
                        new CreateDelayedTriggeredAbilityEffect(new AtTheBeginOfNextEndStepDelayedTriggeredAbility(
                                new ReturnToBattlefieldUnderOwnerControlWithCounterTargetEffect(CounterType.P1P1.createInstance())
                        )), SetTargetPointer.CARD
                )
        ).setText("choose up to one other target creature. When it dies this turn, return that card to the battlefield " +
                "under its owner's control with a +1/+1 counter on it at the beginning of the next end step"))
                .addTarget(new TargetPermanent(0, 1, filter2)));
        this.addAbility(ability);
    }

    private DrLeonardBonesMcCoy(final DrLeonardBonesMcCoy card) {
        super(card);
    }

    @Override
    public DrLeonardBonesMcCoy copy() {
        return new DrLeonardBonesMcCoy(this);
    }
}
