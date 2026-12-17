package mage.cards.h;

import mage.abilities.Ability;
import mage.abilities.effects.OneShotEffect;
import mage.abilities.effects.common.continuous.BoostTargetEffect;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.constants.CardType;
import mage.constants.Duration;
import mage.constants.Outcome;
import mage.game.Game;
import mage.game.permanent.Permanent;
import mage.target.common.TargetCreaturePermanent;
import mage.target.targetpointer.FixedTarget;
import mage.util.CardUtil;
import mage.util.RandomUtil;

import java.util.UUID;

/**
 * @author Claude
 */
public final class HapatosMight extends CardImpl {

    public HapatosMight(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.INSTANT}, "{2}{B}");

        // Target creature gets +X/+0 until end of turn, where X is a number from 0 to 6 chosen at random.
        this.getSpellAbility().addEffect(new HapatosMightEffect());
        this.getSpellAbility().addTarget(new TargetCreaturePermanent());
    }

    private HapatosMight(final HapatosMight card) {
        super(card);
    }

    @Override
    public HapatosMight copy() {
        return new HapatosMight(this);
    }
}

class HapatosMightEffect extends OneShotEffect {

    HapatosMightEffect() {
        super(Outcome.BoostCreature);
        staticText = "target creature gets +X/+0 until end of turn, where X is a number from 0 to 6 chosen at random";
    }

    private HapatosMightEffect(final HapatosMightEffect effect) {
        super(effect);
    }

    @Override
    public HapatosMightEffect copy() {
        return new HapatosMightEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Permanent permanent = game.getPermanent(getTargetPointer().getFirst(game, source));
        if (permanent == null) {
            return false;
        }
        int number = RandomUtil.nextInt(7);
        game.informPlayers(CardUtil.getSourceLogName(game, source) + ": " + number + " was chosen at random");
        game.addEffect(new BoostTargetEffect(number, 0, Duration.EndOfTurn)
                .setTargetPointer(new FixedTarget(permanent, game)), source);
        return true;
    }
}
