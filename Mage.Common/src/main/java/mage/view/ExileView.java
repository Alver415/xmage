

package mage.view;

import java.util.UUID;
import mage.cards.Card;
import mage.constants.ExileLink;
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
    private final ExileLink link;

    public ExileView(ExileZone exileZone, Game game, UUID createdForPlayerId) {
        this.name = exileZone.getName();
        this.id = exileZone.getId();
        this.sourceId = exileZone.getSourceId();
        this.link = exileZone.getLink();
        for (Card card: exileZone.getCards(game)) {
            this.put(card.getId(), new CardView(card, game, CardUtil.canShowAsControlled(card, createdForPlayerId)));
        }
    }

    /** The object whose ability exiled these cards, if known. */
    public UUID getSourceId() {
        return sourceId;
    }

    /** How these cards relate to the source. */
    public ExileLink getLink() {
        return link;
    }

    public String getName() {
        return name;
    }

    public UUID getId() {
        return id;
    }

}
