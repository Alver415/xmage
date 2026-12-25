package mage.game;

import java.io.Serializable;
import java.util.UUID;

/**
 * How a spell or ability left the stack, for clients to show. The stack and what happens on it are public information.
 * See GameState.getStackExits
 */
public class StackExit implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Reason {
        RESOLVED,
        COUNTERED,
        FIZZLED // no legal targets on resolve
    }

    private final int number;
    private final UUID objectId;
    private final Reason reason;

    public StackExit(int number, UUID objectId, Reason reason) {
        this.number = number;
        this.objectId = objectId;
        this.reason = reason;
    }

    /**
     * Counts up through the game (and goes back with a rollback), so a client can tell what it has not shown yet
     */
    public int getNumber() {
        return number;
    }

    /**
     * The spell or ability by its id on the stack
     */
    public UUID getObjectId() {
        return objectId;
    }

    public Reason getReason() {
        return reason;
    }
}
