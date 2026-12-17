package mage.cards.e;

import mage.Mana;
import mage.abilities.Ability;
import mage.abilities.common.LandfallAbility;
import mage.abilities.condition.Condition;
import mage.abilities.condition.common.SourceHasCounterCondition;
import mage.abilities.decorator.ConditionalOneShotEffect;
import mage.abilities.effects.OneShotEffect;
import mage.abilities.effects.common.asthought.PlayFromNotOwnHandZoneTargetEffect;
import mage.abilities.effects.common.counter.AddCountersSourceEffect;
import mage.abilities.effects.mana.BasicManaEffect;
import mage.cards.Card;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.constants.CardType;
import mage.constants.Duration;
import mage.constants.Outcome;
import mage.constants.Zone;
import mage.counters.CounterType;
import mage.game.Game;
import mage.players.Player;
import mage.target.targetpointer.FixedTarget;

import java.util.UUID;

/**
 * @author Claude
 */
public final class ExploratoryMission extends CardImpl {

    private static final Condition condition = new SourceHasCounterCondition(CounterType.QUEST, 5);

    public ExploratoryMission(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.ENCHANTMENT}, "{2}{R}{R}");

        // Landfall -- Whenever a land you control enters, put a quest counter on this enchantment. Then exile cards from the top of your library until you exile a nonland card. You may play that card this turn. If this enchantment has five or more quest counters on it, add {R}{R}.
        Ability ability = new LandfallAbility(new AddCountersSourceEffect(CounterType.QUEST.createInstance()));
        ability.addEffect(new ExploratoryMissionEffect().concatBy("Then"));
        ability.addEffect(new ConditionalOneShotEffect(
                new BasicManaEffect(Mana.RedMana(2)), condition,
                "If this enchantment has five or more quest counters on it, add {R}{R}"
        ));
        this.addAbility(ability);
    }

    private ExploratoryMission(final ExploratoryMission card) {
        super(card);
    }

    @Override
    public ExploratoryMission copy() {
        return new ExploratoryMission(this);
    }
}

class ExploratoryMissionEffect extends OneShotEffect {

    ExploratoryMissionEffect() {
        super(Outcome.PlayForFree);
        staticText = "exile cards from the top of your library until you exile a nonland card. " +
                "You may play that card this turn";
    }

    private ExploratoryMissionEffect(final ExploratoryMissionEffect effect) {
        super(effect);
    }

    @Override
    public ExploratoryMissionEffect copy() {
        return new ExploratoryMissionEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player controller = game.getPlayer(source.getControllerId());
        if (controller == null) {
            return false;
        }
        for (Card card : controller.getLibrary().getCards(game)) {
            controller.moveCards(card, Zone.EXILED, source, game);
            if (!card.isLand(game)) {
                game.addEffect(new PlayFromNotOwnHandZoneTargetEffect(Zone.EXILED, Duration.EndOfTurn)
                        .setTargetPointer(new FixedTarget(card, game)), source);
                break;
            }
        }
        return true;
    }
}
