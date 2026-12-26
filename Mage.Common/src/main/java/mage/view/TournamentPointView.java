package mage.view;

import mage.cards.Card;
import mage.cards.decks.DeckCardLists;
import mage.game.timeline.TournamentPoint;

import java.io.Serializable;

/**
 * A decision on a tournament's timeline (see TimelineView), as one of its players sees it: a pick of the whole table with
 * their own card, or the decks with their own.
 */
public class TournamentPointView implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String kind;
    private final int boosterNum;
    private final int cardNum;
    private final SimpleCardView pick;
    private final DeckCardLists deck;

    /**
     * @param seat the player's, in the order of the tournament's players
     */
    public TournamentPointView(TournamentPoint point, int seat) {
        this.kind = point.getKind().name();
        this.boosterNum = point.getBoosterNum();
        this.cardNum = point.getCardNum();
        if (point.getKind() == TournamentPoint.Kind.PICK) {
            Card card = point.getPicks().get(seat);
            this.pick = new SimpleCardView(card.getId(), card.getExpansionSetCode(), card.getCardNumber(), card.getUsesVariousArt());
        } else {
            this.pick = null;
        }
        this.deck = point.getKind() == TournamentPoint.Kind.DECKS ? point.getDecks().get(seat) : null;
    }

    /**
     * TournamentPoint.Kind name: PICK, or DECKS.
     */
    public String getKind() {
        return kind;
    }

    /**
     * PICK: which of the draft's packs it is from (1 for the first), 0 otherwise.
     */
    public int getBoosterNum() {
        return boosterNum;
    }

    /**
     * PICK: which card from that pack it is (1 for the first), 0 otherwise.
     */
    public int getCardNum() {
        return cardNum;
    }

    /**
     * PICK: the card the player took, null otherwise.
     */
    public SimpleCardView getPick() {
        return pick;
    }

    /**
     * DECKS: the deck the player built, null if they left before that, or otherwise.
     */
    public DeckCardLists getDeck() {
        return deck;
    }
}
