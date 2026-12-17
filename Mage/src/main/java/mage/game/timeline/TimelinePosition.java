package mage.game.timeline;

import java.io.Serializable;

/**
 * A moment of a game's timeline: just before a decision, on a branch.
 * <p>
 * The point counts the decisions made before the moment, from the start of the game along the branch: point 0 is
 * before the first decision, point n is before decision n, and the branch's point count is its end (after its last
 * decision). Points before a branch's fork point are shared with its parent.
 */
public final class TimelinePosition implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int branch;
    private final int point;

    public TimelinePosition(int branch, int point) {
        this.branch = branch;
        this.point = point;
    }

    public int getBranch() {
        return branch;
    }

    public int getPoint() {
        return point;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof TimelinePosition)) {
            return false;
        }
        TimelinePosition other = (TimelinePosition) o;
        return branch == other.branch && point == other.point;
    }

    @Override
    public int hashCode() {
        return 31 * branch + point;
    }

    @Override
    public String toString() {
        return "branch " + branch + " point " + point;
    }
}
