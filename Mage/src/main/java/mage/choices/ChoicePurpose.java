package mage.choices;

/**
 * For GUI: what a choice decides, for a client that shows some choices in its own way
 */
public enum ChoicePurpose {
    GENERAL, // any other choice
    REPLACEMENT_EFFECT, // which replacement effect applies first
    ALTERNATIVE_COST // which alternative cost a spell is cast for, if any
}
