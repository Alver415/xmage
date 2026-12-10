package mage.cards.r;

import mage.MageInt;
import mage.abilities.Ability;
import mage.abilities.common.AttacksTriggeredAbility;
import mage.abilities.common.DiesSourceTriggeredAbility;
import mage.abilities.dynamicvalue.common.SourcePermanentPowerValue;
import mage.abilities.effects.OneShotEffect;
import mage.abilities.effects.keyword.AmassEffect;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.constants.CardType;
import mage.constants.Outcome;
import mage.constants.SubType;
import mage.counters.CounterType;
import mage.filter.StaticFilters;
import mage.game.Game;
import mage.game.permanent.Permanent;
import mage.players.Player;
import mage.target.common.TargetSacrifice;

import java.util.UUID;

/**
 * @author Claude
 */
public final class RhovanionRampager extends CardImpl {

    public RhovanionRampager(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.CREATURE}, "{2}{B}");

        this.subtype.add(SubType.WOLF);
        this.power = new MageInt(3);
        this.toughness = new MageInt(2);

        // Whenever this creature attacks, you may sacrifice another creature. If you do, put a number of +1/+1 counters on this creature equal to the sacrificed creature's power.
        this.addAbility(new AttacksTriggeredAbility(new RhovanionRampagerEffect()));

        // When this creature dies, amass Goblins X, where X is this creature's power.
        this.addAbility(new DiesSourceTriggeredAbility(
                new AmassEffect(SourcePermanentPowerValue.NOT_NEGATIVE, SubType.GOBLIN)
                        .setText("amass Goblins X, where X is this creature's power. <i>(Put X +1/+1 counters " +
                                "on an Army you control. It's also a Goblin. If you don't control an Army, " +
                                "create a 0/0 black Goblin Army creature token first.)</i>")
        ));
    }

    private RhovanionRampager(final RhovanionRampager card) {
        super(card);
    }

    @Override
    public RhovanionRampager copy() {
        return new RhovanionRampager(this);
    }
}

class RhovanionRampagerEffect extends OneShotEffect {

    RhovanionRampagerEffect() {
        super(Outcome.BoostCreature);
        staticText = "you may sacrifice another creature. If you do, put a number of +1/+1 counters " +
                "on this creature equal to the sacrificed creature's power";
    }

    private RhovanionRampagerEffect(final RhovanionRampagerEffect effect) {
        super(effect);
    }

    @Override
    public RhovanionRampagerEffect copy() {
        return new RhovanionRampagerEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player player = game.getPlayer(source.getControllerId());
        if (player == null) {
            return false;
        }
        TargetSacrifice target = new TargetSacrifice(0, 1, StaticFilters.FILTER_ANOTHER_CREATURE);
        player.choose(Outcome.Sacrifice, target, source, game);
        Permanent sacrificed = game.getPermanent(target.getFirstTarget());
        if (sacrificed == null || !sacrificed.sacrifice(source, game)) {
            return false;
        }
        int power = sacrificed.getPower().getValue();
        Permanent permanent = source.getSourcePermanentIfItStillExists(game);
        if (power > 0 && permanent != null) {
            permanent.addCounters(CounterType.P1P1.createInstance(power), source.getControllerId(), source, game);
        }
        return true;
    }
}
