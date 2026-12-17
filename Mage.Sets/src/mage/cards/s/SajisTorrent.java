package mage.cards.s;

import mage.abilities.Ability;
import mage.abilities.effects.OneShotEffect;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.constants.CardType;
import mage.constants.Outcome;
import mage.filter.StaticFilters;
import mage.game.Game;
import mage.game.permanent.Permanent;
import mage.players.Player;
import mage.target.TargetPermanent;
import mage.util.CardUtil;
import mage.util.RandomUtil;

import java.util.UUID;

/**
 * @author Claude
 */
public final class SajisTorrent extends CardImpl {

    public SajisTorrent(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.INSTANT}, "{1}{U}");

        // Tap X creatures, where X is a number from 0 to 5 chosen at random.
        this.getSpellAbility().addEffect(new SajisTorrentEffect());
    }

    private SajisTorrent(final SajisTorrent card) {
        super(card);
    }

    @Override
    public SajisTorrent copy() {
        return new SajisTorrent(this);
    }
}

class SajisTorrentEffect extends OneShotEffect {

    SajisTorrentEffect() {
        super(Outcome.Tap);
        staticText = "tap X creatures, where X is a number from 0 to 5 chosen at random";
    }

    private SajisTorrentEffect(final SajisTorrentEffect effect) {
        super(effect);
    }

    @Override
    public SajisTorrentEffect copy() {
        return new SajisTorrentEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player player = game.getPlayer(source.getControllerId());
        if (player == null) {
            return false;
        }
        int number = RandomUtil.nextInt(6);
        game.informPlayers(CardUtil.getSourceLogName(game, source) + ": " + number + " was chosen at random");
        int count = Math.min(number, game.getBattlefield().count(
                StaticFilters.FILTER_PERMANENT_CREATURE, source.getControllerId(), source, game
        ));
        if (count < 1) {
            return true;
        }
        TargetPermanent target = new TargetPermanent(count, count, StaticFilters.FILTER_PERMANENT_CREATURES);
        target.withNotTarget(true);
        player.choose(outcome, target, source, game);
        for (UUID permanentId : target.getTargets()) {
            Permanent permanent = game.getPermanent(permanentId);
            if (permanent != null) {
                permanent.tap(source, game);
            }
        }
        return true;
    }
}
