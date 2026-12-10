package mage.cards.a;

import mage.abilities.Ability;
import mage.abilities.effects.OneShotEffect;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.constants.CardType;
import mage.constants.Outcome;
import mage.filter.StaticFilters;
import mage.game.Game;
import mage.game.permanent.Permanent;
import mage.util.RandomUtil;

import java.util.UUID;

/**
 * @author Claude
 */
public final class AshuzasBreath extends CardImpl {

    public AshuzasBreath(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.SORCERY}, "{1}{R}");

        // For each creature, choose a number from 0 to 2 at random. Ashuza's Breath deals that much damage to that creature.
        this.getSpellAbility().addEffect(new AshuzasBreathEffect());
    }

    private AshuzasBreath(final AshuzasBreath card) {
        super(card);
    }

    @Override
    public AshuzasBreath copy() {
        return new AshuzasBreath(this);
    }
}

class AshuzasBreathEffect extends OneShotEffect {

    AshuzasBreathEffect() {
        super(Outcome.Damage);
        staticText = "for each creature, choose a number from 0 to 2 at random. " +
                "{this} deals that much damage to that creature";
    }

    private AshuzasBreathEffect(final AshuzasBreathEffect effect) {
        super(effect);
    }

    @Override
    public AshuzasBreathEffect copy() {
        return new AshuzasBreathEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        for (Permanent permanent : game.getBattlefield().getActivePermanents(
                StaticFilters.FILTER_PERMANENT_CREATURE, source.getControllerId(), source, game
        )) {
            int number = RandomUtil.nextInt(3);
            game.informPlayers(permanent.getLogName() + ": " + number + " was chosen at random");
            if (number > 0) {
                permanent.damage(number, source.getSourceId(), source, game);
            }
        }
        return true;
    }
}
