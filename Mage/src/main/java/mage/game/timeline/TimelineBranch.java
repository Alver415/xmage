package mage.game.timeline;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One line of a history (see Timeline). The first branch starts at the beginning; every other one starts at a point of
 * its parent, where somebody decided differently after going back. It shares the parent's points before that fork point.
 *
 * @param <P> a decision on it
 */
public class TimelineBranch<P> {

    private final int id;
    private final TimelineBranch<P> parent;
    private final int forkPoint;
    private final List<P> points = new ArrayList<>(); // own points, from forkPoint on
    private boolean announced; // listeners were told about it (with its first point)

    TimelineBranch(int id, TimelineBranch<P> parent, int forkPoint) {
        this.id = id;
        this.parent = parent;
        this.forkPoint = forkPoint;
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

    TimelineBranch<P> getParent() {
        return parent;
    }

    /**
     * Index of this branch's first own point: points before it are its parent's.
     */
    public int getForkPoint() {
        return forkPoint;
    }

    /**
     * Number of decisions along this branch, from the beginning: its end position.
     */
    public int getPointCount() {
        return forkPoint + points.size();
    }

    /**
     * The branch's own points (from the fork point on).
     */
    public List<P> getPoints() {
        return Collections.unmodifiableList(points);
    }

    /**
     * Any point along the branch, own or inherited.
     */
    public P getPoint(int index) {
        if (index < forkPoint) {
            return parent.getPoint(index);
        }
        return points.get(index - forkPoint);
    }

    void addPoint(P point) {
        points.add(point);
    }

    void replacePoint(int index, P point) {
        points.set(index - forkPoint, point);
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
