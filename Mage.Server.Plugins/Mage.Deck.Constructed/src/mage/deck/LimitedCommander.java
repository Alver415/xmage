package mage.deck;

import mage.cards.decks.DeckValidatorErrorType;

import java.util.Map;

/**
 * Commander deck from a limited pool (Commander draft or sealed): 60 cards or more with the commander, any number of
 * copies. Commanders and colors are checked as in other Commander decks.
 *
 * @author alver415
 */
public class LimitedCommander extends AbstractCommander {

    private static final int DECK_SIZE = 60;

    public LimitedCommander() {
        super("Limited - Commander");
    }

    @Override
    public int getDeckMinSize() {
        return DECK_SIZE - 2; // two partners
    }

    @Override
    protected boolean checkDeckSize(int deckSize, boolean maximumDeckSize) {
        if (deckSize < DECK_SIZE) {
            addError(DeckValidatorErrorType.DECK_SIZE, "Deck", "Must contain at least " + DECK_SIZE + " cards (without a companion): has only " + deckSize + " cards");
            return false;
        }
        return true;
    }

    @Override
    protected boolean checkCounts(int maxCopies, Map<String, Integer> counts) {
        return super.checkCounts(Integer.MAX_VALUE, counts);
    }

    @Override
    protected boolean checkBanned(Map<String, Integer> counts) {
        return true;
    }
}
