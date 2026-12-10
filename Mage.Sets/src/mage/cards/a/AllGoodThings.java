package mage.cards.a;

import mage.abilities.Ability;
import mage.abilities.common.SagaAbility;
import mage.abilities.effects.OneShotEffect;
import mage.cards.Card;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.constants.CardType;
import mage.constants.Outcome;
import mage.constants.SagaChapter;
import mage.constants.SubType;
import mage.game.ExileZone;
import mage.game.Game;
import mage.players.Player;
import mage.target.common.TargetCardInHand;
import mage.util.CardUtil;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/**
 * @author Claude
 */
public final class AllGoodThings extends CardImpl {

    public AllGoodThings(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.ENCHANTMENT}, "{3}{G}{U}");

        this.subtype.add(SubType.SAGA);

        // (As this Saga enters and after your draw step, add a lore counter. Sacrifice after IV.)
        SagaAbility sagaAbility = new SagaAbility(this, SagaChapter.CHAPTER_IV);

        // I, II, III -- Draw two cards, then exile a card from your hand.
        sagaAbility.addChapterEffect(
                this, SagaChapter.CHAPTER_I, SagaChapter.CHAPTER_III,
                new AllGoodThingsExileEffect()
        );

        // IV -- If all cards exiled with this Saga share a card type, you gain 10 life.
        sagaAbility.addChapterEffect(this, SagaChapter.CHAPTER_IV, new AllGoodThingsGainLifeEffect());

        this.addAbility(sagaAbility);
    }

    private AllGoodThings(final AllGoodThings card) {
        super(card);
    }

    @Override
    public AllGoodThings copy() {
        return new AllGoodThings(this);
    }
}

class AllGoodThingsExileEffect extends OneShotEffect {

    AllGoodThingsExileEffect() {
        super(Outcome.DrawCard);
        staticText = "draw two cards, then exile a card from your hand";
    }

    private AllGoodThingsExileEffect(final AllGoodThingsExileEffect effect) {
        super(effect);
    }

    @Override
    public AllGoodThingsExileEffect copy() {
        return new AllGoodThingsExileEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player player = game.getPlayer(source.getControllerId());
        if (player == null) {
            return false;
        }
        player.drawCards(2, source, game);
        if (player.getHand().isEmpty()) {
            return true;
        }
        TargetCardInHand target = new TargetCardInHand();
        target.withNotTarget(true);
        player.choose(Outcome.Exile, player.getHand(), target, source, game);
        Card card = game.getCard(target.getFirstTarget());
        if (card == null) {
            return true;
        }
        player.moveCardsToExile(
                card, source, game, true,
                CardUtil.getExileZoneId(game, source),
                CardUtil.getSourceName(game, source)
        );
        return true;
    }
}

class AllGoodThingsGainLifeEffect extends OneShotEffect {

    AllGoodThingsGainLifeEffect() {
        super(Outcome.GainLife);
        staticText = "if all cards exiled with this Saga share a card type, you gain 10 life";
    }

    private AllGoodThingsGainLifeEffect(final AllGoodThingsGainLifeEffect effect) {
        super(effect);
    }

    @Override
    public AllGoodThingsGainLifeEffect copy() {
        return new AllGoodThingsGainLifeEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player player = game.getPlayer(source.getControllerId());
        ExileZone exileZone = game.getExile().getExileZone(CardUtil.getExileZoneId(game, source));
        if (player == null || exileZone == null || exileZone.isEmpty()) {
            return false;
        }
        Set<CardType> sharedTypes = EnumSet.allOf(CardType.class);
        for (Card card : exileZone.getCards(game)) {
            sharedTypes.retainAll(card.getCardType(game));
        }
        if (!sharedTypes.isEmpty()) {
            player.gainLife(10, game, source);
        }
        return true;
    }
}
