package mage.gateway.library;

import mage.cards.decks.Deck;
import mage.cards.decks.DeckCardLists;
import mage.cards.decks.DeckValidator;
import mage.cards.decks.DeckValidatorError;
import mage.cards.decks.DeckValidatorErrorType;
import mage.cards.decks.DeckValidatorFactory;
import mage.cards.decks.importer.DeckImporter;
import mage.cards.repository.CardInfo;
import mage.cards.repository.CardRepository;
import mage.game.GameException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * What XMage's client does with its own card database: deck import, deck validation and card lookup. Needs the card
 * database and the deck types of a server, so it is offered by a gateway that runs its own server (standalone.Main --local).
 *
 * @author Alex Alvarez
 */
public class Library {

    /**
     * Most cards a lookup returns
     */
    public static final int MAX_CARDS = 100;

    public static final class DeckImport {

        private final DeckCardLists deck;
        private final List<String> errors;

        public DeckImport(DeckCardLists deck, List<String> errors) {
            this.deck = deck;
            this.errors = errors;
        }

        public DeckCardLists getDeck() {
            return deck;
        }

        public List<String> getErrors() {
            return errors;
        }
    }

    public static final class DeckCheck {

        private final boolean valid;
        private final List<DeckValidatorError> errors;

        public DeckCheck(boolean valid, List<DeckValidatorError> errors) {
            this.valid = valid;
            this.errors = errors;
        }

        public boolean isValid() {
            return valid;
        }

        public List<DeckValidatorError> getErrors() {
            return errors;
        }
    }

    /**
     * One printing of a card
     */
    public static final class Printing {

        private final String name;
        private final String setCode;
        private final String cardNumber;

        public Printing(String name, String setCode, String cardNumber) {
            this.name = name;
            this.setCode = setCode;
            this.cardNumber = cardNumber;
        }

        public String getName() {
            return name;
        }

        public String getSetCode() {
            return setCode;
        }

        public String getCardNumber() {
            return cardNumber;
        }
    }

    /**
     * Reads deck text in any format XMage's clipboard import accepts
     */
    public DeckImport importDeck(String text) {
        StringBuilder errors = new StringBuilder();
        DeckCardLists deck = DeckImporter.importDeckFromText(text, errors);
        List<String> lines = new ArrayList<>();
        for (String line : errors.toString().split("\\R")) {
            if (!line.trim().isEmpty()) {
                lines.add(line.trim());
            }
        }
        return new DeckImport(deck, lines);
    }

    public Set<String> getDeckTypes() {
        return new TreeSet<>(DeckValidatorFactory.instance.getDeckTypes());
    }

    /**
     * The registered deck type for a deck type or a deck validator's name: tables report their validator's name
     * (TableView.getDeckType, such as "Commander"), validators are registered as "Variant Magic - Commander"
     *
     * @return null if neither
     */
    private String findDeckType(String deckType) {
        if (DeckValidatorFactory.instance.getDeckTypes().contains(deckType)) {
            return deckType;
        }
        for (String type : DeckValidatorFactory.instance.getDeckTypes()) {
            DeckValidator validator = DeckValidatorFactory.instance.createDeckValidator(type);
            if (validator != null && validator.getName().equals(deckType)) {
                return type;
            }
        }
        return null;
    }

    /**
     * Checks a deck as the server does when a player joins a table with it
     *
     * @param deckType a deck type, or the deck validator's name a table reports
     */
    public DeckCheck validateDeck(String deckType, DeckCardLists cards) {
        String type = findDeckType(deckType);
        if (type == null) {
            throw new IllegalArgumentException("Unknown deck type '" + deckType + "'; GET /v1/library/deck-types lists them");
        }
        DeckValidator validator = DeckValidatorFactory.instance.createDeckValidator(type);
        if (validator == null) {
            throw new IllegalStateException("Can't create the validator for deck type " + deckType);
        }
        Deck deck;
        try {
            deck = Deck.load(cards, false, false);
        } catch (GameException e) {
            return new DeckCheck(false, Collections.singletonList(
                    new DeckValidatorError(DeckValidatorErrorType.PRIMARY, "Cards", e.getMessage(), null)));
        }
        boolean valid = validator.validate(deck);
        return new DeckCheck(valid, validator.getErrorsListSorted());
    }

    /**
     * The printings of the card with this exact name
     */
    public List<Printing> findCards(String name, int limit) {
        List<Printing> printings = new ArrayList<>();
        for (CardInfo card : CardRepository.instance.findCards(name, Math.max(1, Math.min(limit, MAX_CARDS)))) {
            printings.add(new Printing(card.getName(), card.getSetCode(), card.getCardNumber()));
        }
        return printings;
    }
}
