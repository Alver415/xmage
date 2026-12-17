package mage.cards.a;

import mage.MageInt;
import mage.abilities.Ability;
import mage.abilities.dynamicvalue.common.ParleyCount;
import mage.abilities.effects.OneShotEffect;
import mage.abilities.keyword.VigilanceAbility;
import mage.abilities.triggers.BeginningOfCombatTriggeredAbility;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.constants.AbilityWord;
import mage.constants.CardType;
import mage.constants.Outcome;
import mage.constants.SubType;
import mage.constants.SuperType;
import mage.counters.CounterType;
import mage.game.Game;
import mage.game.permanent.Permanent;
import mage.players.Player;

import java.util.UUID;

/**
 * @author Claude
 */
public final class AmbassadorKEhleyr extends CardImpl {

    public AmbassadorKEhleyr(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.CREATURE}, "{2}{W}");

        this.supertype.add(SuperType.LEGENDARY);
        this.subtype.add(SubType.KLINGON);
        this.subtype.add(SubType.HUMAN);
        this.subtype.add(SubType.ADVISOR);
        this.power = new MageInt(2);
        this.toughness = new MageInt(2);

        // Vigilance
        this.addAbility(VigilanceAbility.getInstance());

        // Parley -- At the beginning of combat on your turn, each player reveals the top card of their library, then draws a card. For each nonland card revealed this way, put a +1/+1 counter on Ambassador K'Ehleyr.
        this.addAbility(new BeginningOfCombatTriggeredAbility(new AmbassadorKEhleyrEffect())
                .setAbilityWord(AbilityWord.PARLEY));
    }

    private AmbassadorKEhleyr(final AmbassadorKEhleyr card) {
        super(card);
    }

    @Override
    public AmbassadorKEhleyr copy() {
        return new AmbassadorKEhleyr(this);
    }
}

class AmbassadorKEhleyrEffect extends OneShotEffect {

    AmbassadorKEhleyrEffect() {
        super(Outcome.Benefit);
        staticText = "each player reveals the top card of their library, then draws a card. " +
                "For each nonland card revealed this way, put a +1/+1 counter on {this}";
    }

    private AmbassadorKEhleyrEffect(final AmbassadorKEhleyrEffect effect) {
        super(effect);
    }

    @Override
    public AmbassadorKEhleyrEffect copy() {
        return new AmbassadorKEhleyrEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player controller = game.getPlayer(source.getControllerId());
        if (controller == null) {
            return false;
        }
        int parley = ParleyCount.getInstance().calculate(game, source, this);
        for (UUID playerId : game.getState().getPlayersInRange(controller.getId(), game)) {
            Player player = game.getPlayer(playerId);
            if (player != null) {
                player.drawCards(1, source, game);
            }
        }
        Permanent permanent = source.getSourcePermanentIfItStillExists(game);
        if (parley > 0 && permanent != null) {
            permanent.addCounters(CounterType.P1P1.createInstance(parley), source.getControllerId(), source, game);
        }
        return true;
    }
}
