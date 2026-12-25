package mage.game;

import java.io.Serializable;
import java.util.UUID;

/**
 * Why a permanent left the battlefield, for clients to show: a view only tells that it is gone. It is public information.
 * See GameState.getPermanentExits
 */
public class PermanentExit implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Reason {
        DESTROYED,
        SACRIFICED
    }

    private final int number;
    private final UUID permanentId;
    private final Reason reason;

    public PermanentExit(int number, UUID permanentId, Reason reason) {
        this.number = number;
        this.permanentId = permanentId;
        this.reason = reason;
    }

    /**
     * Counts up through the game (and goes back with a rollback), so a client can tell what it has not shown yet
     */
    public int getNumber() {
        return number;
    }

    public UUID getPermanentId() {
        return permanentId;
    }

    public Reason getReason() {
        return reason;
    }
}
