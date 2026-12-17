package mage.game.timeline;

import mage.players.DecisionLog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One line of a game's history. The first branch starts with the game; every other one starts at a point of its
 * parent, where a player decided differently after a seek. It shares the parent's points before that fork point.
 */
public final class TimelineBranch {

    private final int id;
    private final TimelineBranch parent;
    private final int forkPoint;
    private final List<DecisionLog.Entry> line; // whole line from the start of the game, prefix shared with the parent
    private final List<TimelinePoint> points = new ArrayList<>(); // own points, from forkPoint on
    private boolean announced; // listeners were told about it (with its first point)

    TimelineBranch(int id, TimelineBranch parent, int forkPoint, List<DecisionLog.Entry> line) {
        this.id = id;
        this.parent = parent;
        this.forkPoint = forkPoint;
        this.line = line;
    }

    public int getId() {
        return id;
    }

    /**
     * Branch this one forked from, or -1 for the first branch.
     */
    public int getParentId() {
        return parent == null ? -1 : parent.id;
    }

    TimelineBranch getParent() {
        return parent;
    }

    /**
     * Index of this branch's first own point: points before it are its parent's.
     */
    public int getForkPoint() {
        return forkPoint;
    }

    /**
     * Number of decisions along this branch, from the start of the game: its end position.
     */
    public int getPointCount() {
        return forkPoint + points.size();
    }

    /**
     * The branch's own points (from the fork point on).
     */
    public List<TimelinePoint> getPoints() {
        return Collections.unmodifiableList(points);
    }

    /**
     * Any point along the branch, own or inherited.
     */
    public TimelinePoint getPoint(int index) {
        if (index < forkPoint) {
            return parent.getPoint(index);
        }
        return points.get(index - forkPoint);
    }

    List<DecisionLog.Entry> getLine() {
        return line;
    }

    void addPoint(TimelinePoint point) {
        points.add(point);
    }

    void replacePoint(TimelinePoint point) {
        points.set(point.getIndex() - forkPoint, point);
    }

    boolean isAnnounced() {
        return announced;
    }

    void setAnnounced() {
        announced = true;
    }

    @Override
    public String toString() {
        return "branch " + id + " (parent " + getParentId() + " at " + forkPoint + ", " + getPointCount() + " points)";
    }
}
