package mage.cards.m;

import mage.abilities.Ability;
import mage.abilities.common.SimpleActivatedAbility;
import mage.abilities.costs.common.DiscardCardCost;
import mage.abilities.costs.mana.ManaCostsImpl;
import mage.abilities.effects.OneShotEffect;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.constants.CardType;
import mage.constants.Outcome;
import mage.game.Game;
import mage.game.permanent.token.Token;
import mage.game.permanent.token.ZombieToken;
import mage.util.CardUtil;
import mage.util.RandomUtil;

import java.util.UUID;

/**
 * @author Claude
 */
public final class MurgishCemetery extends CardImpl {

    public MurgishCemetery(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.ENCHANTMENT}, "{4}{B}{B}");

        // {3}{B}, Discard a card: Create an X/X black Zombie creature token, where X is a number from 2 to 6 chosen at random.
        Ability ability = new SimpleActivatedAbility(new MurgishCemeteryEffect(), new ManaCostsImpl<>("{3}{B}"));
        ability.addCost(new DiscardCardCost());
        this.addAbility(ability);
    }

    private MurgishCemetery(final MurgishCemetery card) {
        super(card);
    }

    @Override
    public MurgishCemetery copy() {
        return new MurgishCemetery(this);
    }
}

class MurgishCemeteryEffect extends OneShotEffect {

    MurgishCemeteryEffect() {
        super(Outcome.PutCreatureInPlay);
        staticText = "create an X/X black Zombie creature token, where X is a number from 2 to 6 chosen at random";
    }

    private MurgishCemeteryEffect(final MurgishCemeteryEffect effect) {
        super(effect);
    }

    @Override
    public MurgishCemeteryEffect copy() {
        return new MurgishCemeteryEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        int number = 2 + RandomUtil.nextInt(5);
        game.informPlayers(CardUtil.getSourceLogName(game, source) + ": " + number + " was chosen at random");
        Token token = new ZombieToken();
        token.setPower(number);
        token.setToughness(number);
        return token.putOntoBattlefield(1, game, source, source.getControllerId());
    }
}
