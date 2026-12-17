package mage.view;

import mage.game.timeline.TimelinePoint;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A decision on a game's timeline (see TimelineView): who decided, what kind of decision, and when. Seeking to it
 * goes back to just before it. What was chosen is not part of it, only what the game log said of it.
 */
public class TimelinePointView implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int index;
    private final int turn;
    private final String step;
    private final UUID activePlayerId;
    private final UUID playerId;
    private final String decision;
    private final ArrayList<String> log;
    private final ArrayList<String> logAfter;

    public TimelinePointView(TimelinePoint point) {
        this.index = point.getIndex();
        this.turn = point.getTurn();
        this.step = point.getStep() == null ? null : point.getStep().name();
        this.activePlayerId = point.getActivePlayerId();
        this.playerId = point.getPlayerId();
        this.decision = point.getDecision();
        this.log = new ArrayList<>(point.getLog());
        this.logAfter = new ArrayList<>(point.getLogAfter());
    }

    /**
     * Number of decisions before this one, from the start of the game along its branch.
     */
    public int getIndex() {
        return index;
    }

    public int getTurn() {
        return turn;
    }

    /**
     * PhaseStep name, such as PRECOMBAT_MAIN; null before the first turn.
     */
    public String getStep() {
        return step;
    }

    public UUID getActivePlayerId() {
        return activePlayerId;
    }

    /**
     * The player who decided.
     */
    public UUID getPlayerId() {
        return playerId;
    }

    /**
     * Kind of decision, named after the engine's Player method: priority, chooseTarget, chooseTargetCards,
     * chooseUse, chooseMode, chooseChoice, selectAttackers, selectBlockers, playMana, announceX, getAmount...
     */
    public String getDecision() {
        return decision;
    }

    /**
     * The game log while the decision was made (what it did), with its markup; see TimelinePoint.getLog.
     */
    public List<String> getLog() {
        return log;
    }

    /**
     * The game log after the decision until the next one (what followed), with its markup; see
     * TimelinePoint.getLogAfter.
     */
    public List<String> getLogAfter() {
        return logAfter;
    }
}
