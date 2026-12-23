

package mage.view;

import java.util.UUID;
import mage.cards.Card;
import mage.game.ExileZone;
import mage.game.Game;
import mage.util.CardUtil;

/**
 *
 * @author BetaSteward_at_googlemail.com
 */
public class ExileView extends CardsView {
    private static final long serialVersionUID = 1L;

    private final String name;
    private final UUID id;
    private final UUID sourceId;
    private final boolean prepared;

    public ExileView(ExileZone exileZone, Game game, UUID createdForPlayerId) {
        this.name = exileZone.getName();
        this.id = exileZone.getId();
        this.sourceId = exileZone.getSourceId();
        this.prepared = exileZone.isPrepared();
        for (Card card: exileZone.getCards(game)) {
            this.put(card.getId(), new CardView(card, game, CardUtil.canShowAsControlled(card, createdForPlayerId)));
        }
    }

    /** The object whose ability exiled these cards, if known. */
    public UUID getSourceId() {
        return sourceId;
    }

    /** Whether this zone holds a prepared spell's castable copy. */
    public boolean isPrepared() {
        return prepared;
    }

    public String getName() {
        return name;
    }

    public UUID getId() {
        return id;
    }

}
