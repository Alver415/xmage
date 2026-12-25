package mage.game;

import java.io.Serializable;
import java.util.UUID;

/**
 * Damage dealt to a player or permanent, for clients to show: who dealt how much to whom. Damage is public information.
 * See GameState.getDamageDealt
 */
public class DamageDealt implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int number;
    private final UUID sourceId;
    private final UUID targetId;
    private final int amount;
    private final boolean combat;

    public DamageDealt(int number, UUID sourceId, UUID targetId, int amount, boolean combat) {
        this.number = number;
        this.sourceId = sourceId;
        this.targetId = targetId;
        this.amount = amount;
        this.combat = combat;
    }

    /**
     * Counts up through the game (and goes back with a rollback), so a client can tell what it has not shown yet
     */
    public int getNumber() {
        return number;
    }

    public UUID getSourceId() {
        return sourceId;
    }

    public UUID getTargetId() {
        return targetId;
    }

    public int getAmount() {
        return amount;
    }

    public boolean isCombat() {
        return combat;
    }
}
