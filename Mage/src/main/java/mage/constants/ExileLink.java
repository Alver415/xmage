package mage.constants;

/**
 * How the cards of an exile zone relate to the zone's source object, so a client can show them with it.
 */
public enum ExileLink {
    // exiled by the source's ability (imprint, hideaway, "until this leaves the battlefield")
    EXILED,
    // the source's prepared spell copy
    PREPARED,
    // encoded on the source by cipher
    ENCODED,
    // haunting the source
    HAUNTING
}
