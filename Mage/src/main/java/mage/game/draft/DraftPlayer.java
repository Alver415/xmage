
package mage.game.draft;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import mage.cards.Card;
import mage.cards.decks.Deck;
import mage.players.Player;

/**
 *
 * @author BetaSteward_at_googlemail.com
 */
public class DraftPlayer {

    protected UUID id;
    protected Player player;
    protected Deck deck;
    protected List<Card> booster;
    protected Card picked; // from the current booster
    protected boolean picking;
    protected boolean boosterSent; // server sent current booster
    protected boolean boosterLoaded; // client confirmed current booster (computer do not confirm and always false)
    protected boolean joined = false;
    protected Set<UUID> hiddenCards;
    protected UUID markedCard; // user's choice for autopick on pick timeout, from the current booster only
    protected long pickDeadline; // end time of the current pick (from the first booster send to that player), 0 - not sent yet or unlimited time
    protected List<DraftPickSuggest> pickSuggests; // suggested cards of the current booster, null - not calculated yet

    public DraftPlayer(Player player) {
        id = UUID.randomUUID();
        this.player = player;
        this.deck = new Deck();
        hiddenCards = new HashSet<>();
    }

    public UUID getId() {
        return id;
    }

    public Player getPlayer() {
        return player;
    }

    public void prepareDeck() {
        if (!hiddenCards.isEmpty()) {
            Set<Card> cardsToDeck = new HashSet<>();
            for (Card card : deck.getSideboard()) {
                if (!hiddenCards.contains(card.getId())) {
                    cardsToDeck.add(card);
                }
            }
            for (Card card : cardsToDeck) {
                deck.getSideboard().remove(card);
                deck.getCards().add(card);
            }
        }
    }

    public Deck getDeck() {
        return deck;
    }

    public void addPick(Card card, Set<UUID> hiddenCards) {
        deck.getSideboard().add(card);
        if (hiddenCards != null) {
            this.hiddenCards = hiddenCards;
        }
        booster.remove(card);
        picked = card;
        picking = false;
        markedCard = null;
        pickSuggests = null;
    }

    /**
     * The card taken from the current booster, null while it is not taken
     */
    public Card getPicked() {
        return picked;
    }

    /**
     * Gives the player what they have before a pick: the booster to pick from, and the cards picked before
     */
    public void deal(List<Card> booster, Collection<Card> picks) {
        this.booster = new ArrayList<>(booster);
        this.deck = new Deck();
        this.deck.getSideboard().addAll(picks);
        this.picked = null;
        this.picking = false;
        this.boosterLoaded = false; // human will receive new pick, computer with choose new pick
    }

    /**
     * Takes another player's place in the draft, with the cards they have
     */
    void takeOver(DraftPlayer oldPlayer) {
        deal(oldPlayer.getBooster(), oldPlayer.deck.getSideboard());
        picked = oldPlayer.picked;
    }

    public List<Card> getBooster() {
        if (booster == null) {
            return null;
        }
        synchronized (booster) {
            return new ArrayList<>(booster);
        }
    }

    public void setPickingAndSending() {
        // new round - new booster start to sending
        this.picking = true;
        this.boosterLoaded = false;
        this.boosterSent = false;
        this.markedCard = null;
        this.pickDeadline = 0;
        this.pickSuggests = null;
    }

    public UUID getMarkedCard() {
        return markedCard;
    }

    public void setMarkedCard(UUID markedCard) {
        this.markedCard = markedCard;
    }

    public boolean isPicking() {
        return picking;
    }

    public boolean isJoined() {
        return joined;
    }

    public void setJoined() {
        this.joined = true;
    }

    public boolean isBoosterSent() {
        return boosterSent;
    }

    public void setBoosterSent() {
        this.boosterSent = true;
        this.boosterLoaded = false; // new booster sent, so client must confirmed it
    }

    public void setBoosterLoaded() {
        boosterLoaded = true;
    }
    
    public void setBoosterNotLoaded() {
        boosterLoaded = false;
    }
    
    public boolean isBoosterLoaded() {
        return boosterLoaded;
    }

    /**
     * Suggested cards of the current booster, null - not calculated yet
     */
    public List<DraftPickSuggest> getPickSuggests() {
        return pickSuggests == null ? null : Collections.unmodifiableList(pickSuggests);
    }

    public void setPickSuggests(List<DraftPickSuggest> pickSuggests) {
        this.pickSuggests = pickSuggests == null ? null : new ArrayList<>(pickSuggests);
    }

    public long getPickDeadline() {
        return pickDeadline;
    }

    public void setPickDeadline(long pickDeadline) {
        this.pickDeadline = pickDeadline;
    }
}
