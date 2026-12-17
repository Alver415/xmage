package mage.game.timeline;

import mage.constants.PhaseStep;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * A decision on a game's timeline: who decided what kind of thing, and when, and what the game log said while it was
 * made and after it, until the next decision. Its choices are not part of it (they may be hidden information); seeking to the point goes
 * back to just before it.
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
    private final List<String> log;
    private final List<String> logAfter;

    TimelinePoint(int index, int entryIndex, int turn, PhaseStep step, UUID activePlayerId, UUID playerId, String decision,
                  List<String> log, List<String> logAfter) {
        this.index = index;
        this.entryIndex = entryIndex;
        this.turn = turn;
        this.step = step;
        this.activePlayerId = activePlayerId;
        this.playerId = playerId;
        this.decision = decision;
        this.log = Collections.unmodifiableList(new ArrayList<>(log));
        this.logAfter = Collections.unmodifiableList(new ArrayList<>(logAfter));
    }

    /**
     * The same point, with what the game logged after it (see getLogAfter).
     */
    TimelinePoint withLogAfter(List<String> lines) {
        return new TimelinePoint(index, entryIndex, turn, step, activePlayerId, playerId, decision, log, lines);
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

    /**
     * What the game log said while the decision was made: what it did, such as casting a spell (nothing for a pass).
     * The game log's lines, with their markup; at most GameTimeline.MAX_LOG_LINES.
     */
    public List<String> getLog() {
        return log;
    }

    /**
     * What the game log said after the decision, until the next decision began: what followed from it, such as a
     * spell resolving after the last pass. Known once the next decision begins (TimelineEvent.Kind.POINT_COMPLETED),
     * empty before. At most GameTimeline.MAX_LOG_LINES.
     */
    public List<String> getLogAfter() {
        return logAfter;
    }

    @Override
    public String toString() {
        return "#" + index + " turn " + turn + " " + step + " " + decision + " " + playerId;
    }
}
