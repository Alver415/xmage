package mage.constants;

/**
 * What a choice of targets or cards is for, so a client can name it without reading the question's wording.
 */
public enum TargetPurpose {
    GENERAL,
    DISCARD,
    SACRIFICE,
    // which attacker a blocker blocks
    BLOCK,
    // who takes the first turn
    STARTING_PLAYER
}
