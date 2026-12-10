package mage.cards.u;

import mage.abilities.Ability;
import mage.abilities.common.SagaAbility;
import mage.abilities.effects.Effects;
import mage.abilities.effects.OneShotEffect;
import mage.abilities.effects.common.DrawCardSourceControllerEffect;
import mage.abilities.effects.common.DrawCardTargetEffect;
import mage.cards.Card;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.cards.Cards;
import mage.cards.CardsImpl;
import mage.constants.CardType;
import mage.constants.Outcome;
import mage.constants.SagaChapter;
import mage.constants.SubType;
import mage.constants.Zone;
import mage.filter.FilterCard;
import mage.game.Game;
import mage.game.permanent.Permanent;
import mage.players.Player;
import mage.target.TargetCard;
import mage.target.common.TargetCreaturePermanent;
import mage.target.common.TargetOpponent;

import java.util.UUID;

/**
 * @author Claude
 */
public final class Unification extends CardImpl {

    public Unification(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.ENCHANTMENT}, "{3}{W}{U}");

        this.subtype.add(SubType.SAGA);

        // (As this Saga enters and after your draw step, add a lore counter. Sacrifice after III.)
        SagaAbility sagaAbility = new SagaAbility(this);

        // I -- The owner of up to one target creature draws two cards, then shuffles that creature into their library.
        sagaAbility.addChapterEffect(
                this, SagaChapter.CHAPTER_I,
                new UnificationShuffleEffect(), new TargetCreaturePermanent(0, 1)
        );

        // II -- You may put a Spacecraft card from your hand or graveyard onto the battlefield.
        sagaAbility.addChapterEffect(this, SagaChapter.CHAPTER_II, new UnificationSpacecraftEffect());

        // III -- You and target opponent each draw two cards.
        sagaAbility.addChapterEffect(
                this, SagaChapter.CHAPTER_III,
                new Effects(
                        new DrawCardSourceControllerEffect(2).setText("you"),
                        new DrawCardTargetEffect(2).setText("and target opponent each draw two cards")
                ), new TargetOpponent()
        );
        this.addAbility(sagaAbility);
    }

    private Unification(final Unification card) {
        super(card);
    }

    @Override
    public Unification copy() {
        return new Unification(this);
    }
}

class UnificationShuffleEffect extends OneShotEffect {

    UnificationShuffleEffect() {
        super(Outcome.Removal);
        staticText = "the owner of up to one target creature draws two cards, " +
                "then shuffles that creature into their library";
    }

    private UnificationShuffleEffect(final UnificationShuffleEffect effect) {
        super(effect);
    }

    @Override
    public UnificationShuffleEffect copy() {
        return new UnificationShuffleEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Permanent permanent = game.getPermanent(getTargetPointer().getFirst(game, source));
        if (permanent == null) {
            return false;
        }
        Player owner = game.getPlayer(permanent.getOwnerId());
        if (owner == null) {
            return false;
        }
        owner.drawCards(2, source, game);
        owner.shuffleCardsToLibrary(permanent, game, source);
        return true;
    }
}

class UnificationSpacecraftEffect extends OneShotEffect {

    private static final FilterCard filter = new FilterCard("a Spacecraft card");

    static {
        filter.add(SubType.SPACECRAFT.getPredicate());
    }

    UnificationSpacecraftEffect() {
        super(Outcome.PutCardInPlay);
        staticText = "you may put a Spacecraft card from your hand or graveyard onto the battlefield";
    }

    private UnificationSpacecraftEffect(final UnificationSpacecraftEffect effect) {
        super(effect);
    }

    @Override
    public UnificationSpacecraftEffect copy() {
        return new UnificationSpacecraftEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player controller = game.getPlayer(source.getControllerId());
        if (controller == null) {
            return false;
        }
        Cards cards = new CardsImpl();
        cards.addAllCards(controller.getHand().getCards(filter, source.getControllerId(), source, game));
        cards.addAllCards(controller.getGraveyard().getCards(filter, source.getControllerId(), source, game));
        if (cards.isEmpty()) {
            return true;
        }
        TargetCard target = new TargetCard(0, 1, Zone.ALL, filter);
        target.withNotTarget(true);
        controller.choose(outcome, cards, target, source, game);
        Card card = game.getCard(target.getFirstTarget());
        if (card != null) {
            controller.moveCards(card, Zone.BATTLEFIELD, source, game);
        }
        return true;
    }
}
