package mage.game.timeline;

import mage.players.DecisionLog;

import java.util.List;

/**
 * One line of a game's history, with everything its players decided along it.
 */
public final class GameBranch extends TimelineBranch<TimelinePoint> {

    private final List<DecisionLog.Entry> line; // whole line from the start of the game, prefix shared with the parent

    GameBranch(int id, GameBranch parent, int forkPoint, List<DecisionLog.Entry> line) {
        super(id, parent, forkPoint);
        this.line = line;
    }

    List<DecisionLog.Entry> getLine() {
        return line;
    }
}
