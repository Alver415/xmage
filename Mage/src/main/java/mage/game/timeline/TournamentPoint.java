package mage.game.timeline;

import mage.cards.Card;
import mage.cards.decks.DeckCardInfo;
import mage.cards.decks.DeckCardLists;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One decision of a tournament, made by the whole table (see TournamentTimeline): a card each, or a deck each. The
 * players are in the tournament's seat order.
 */
public final class TournamentPoint {

    /**
     * What is decided at a point.
     */
    public enum Kind {
        /**
         * Everybody takes a card from the pack in front of them.
         */
        PICK,
        /**
         * Everybody builds a deck from their cards.
         */
        DECKS,
        /**
         * The game with those decks. It is no point of its own: it has a timeline too, see GameTimeline.
         */
        GAME
    }

    private final Kind kind;
    private final int boosterNum;
    private final int cardNum;
    private final List<Card> picks;
    private final List<DeckCardLists> decks;

    private TournamentPoint(Kind kind, int boosterNum, int cardNum, List<Card> picks, List<DeckCardLists> decks) {
        this.kind = kind;
        this.boosterNum = boosterNum;
        this.cardNum = cardNum;
        this.picks = Collections.unmodifiableList(new ArrayList<>(picks));
        this.decks = Collections.unmodifiableList(new ArrayList<>(decks));
    }

    /**
     * @param picks the card each player took
     */
    public static TournamentPoint pick(int boosterNum, int cardNum, List<Card> picks) {
        return new TournamentPoint(Kind.PICK, boosterNum, cardNum, picks, Collections.emptyList());
    }

    /**
     * @param decks each player's deck, null for one who left before building it
     */
    public static TournamentPoint decks(List<DeckCardLists> decks) {
        return new TournamentPoint(Kind.DECKS, 0, 0, Collections.emptyList(), decks);
    }

    public Kind getKind() {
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

    public List<Card> getPicks() {
        return picks;
    }

    public List<DeckCardLists> getDecks() {
        return decks;
    }

    /**
     * Whether the table decided the same: everybody took the same card, or built a deck of the same cards.
     */
    boolean isSameDecision(TournamentPoint other) {
        if (kind != other.kind || picks.size() != other.picks.size() || decks.size() != other.decks.size()) {
            return false;
        }
        for (int i = 0; i < picks.size(); i++) {
            if (!picks.get(i).getId().equals(other.picks.get(i).getId())) {
                return false;
            }
        }
        for (int i = 0; i < decks.size(); i++) {
            if (!cardsOf(decks.get(i)).equals(cardsOf(other.decks.get(i)))) {
                return false;
            }
        }
        return true;
    }

    // the cards of a deck, whatever order they were added in
    private static List<List<String>> cardsOf(DeckCardLists deck) {
        List<List<String>> cards = new ArrayList<>();
        if (deck != null) {
            cards.add(namesOf(deck.getCards()));
            cards.add(namesOf(deck.getSideboard()));
        }
        return cards;
    }

    private static List<String> namesOf(List<DeckCardInfo> cards) {
        List<String> names = new ArrayList<>();
        for (DeckCardInfo card : cards) {
            for (int i = 0; i < card.getAmount(); i++) {
                names.add(card.getSetCode() + ' ' + card.getCardNumber() + ' ' + card.getCardName());
            }
        }
        Collections.sort(names);
        return names;
    }

    @Override
    public String toString() {
        return kind + (kind == Kind.PICK ? " " + boosterNum + "/" + cardNum : "");
    }
}
