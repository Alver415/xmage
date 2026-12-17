package mage.game.timeline;

import mage.constants.PhaseStep;

import java.io.Serializable;
import java.util.UUID;

/**
 * A decision on a game's timeline: who decided what kind of thing, and when. Its choices are not part of it (they
 * may be hidden information); seeking to the point goes back to just before it.
 */
public final class TimelinePoint implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int index;
    private final transient int entryIndex; // where the decision begins in its branch's line, see DecisionLog
    private final int turn;
    private final PhaseStep step;
    private final UUID activePlayerId;
    private final UUID playerId;
    private final String decision;

    TimelinePoint(int index, int entryIndex, int turn, PhaseStep step, UUID activePlayerId, UUID playerId, String decision) {
        this.index = index;
        this.entryIndex = entryIndex;
        this.turn = turn;
        this.step = step;
        this.activePlayerId = activePlayerId;
        this.playerId = playerId;
        this.decision = decision;
    }

    /**
     * Number of decisions before this one along its branch, from the start of the game.
     */
    public int getIndex() {
        return index;
    }

    int getEntryIndex() {
        return entryIndex;
    }

    public int getTurn() {
        return turn;
    }

    /**
     * Step of the turn, null before the first turn.
     */
    public PhaseStep getStep() {
        return step;
    }

    public UUID getActivePlayerId() {
        return activePlayerId;
    }

    /**
     * The player who made the decision.
     */
    public UUID getPlayerId() {
        return playerId;
    }

    /**
     * Kind of decision: the Player method that asked for it, such as priority, chooseTarget, chooseUse,
     * selectAttackers or playMana.
     */
    public String getDecision() {
        return decision;
    }

    @Override
    public String toString() {
        return "#" + index + " turn " + turn + " " + step + " " + decision + " " + playerId;
    }
}
