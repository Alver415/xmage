package mage.view;

import mage.game.timeline.TimelineBranch;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/**
 * A line of a game's or tournament's history (see TimelineView). Branch 0 starts with it; any other one starts at its
 * fork point, where somebody decided differently after a seek, and shares the points before it with its parent.
 *
 * @param <V> a decision, see TimelineView
 */
public class TimelineBranchView<V extends Serializable> implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int id;
    private final int parentId;
    private final int forkPoint;
    private final int pointCount;
    private final List<V> points;

    /**
     * @param toView     makes the view of a point
     * @param withPoints false for a branch just added (its points come in POINT_ADDED events)
     */
    public <P> TimelineBranchView(TimelineBranch<P> branch, Function<? super P, V> toView, boolean withPoints) {
        this.id = branch.getId();
        this.parentId = branch.getParentId();
        this.forkPoint = branch.getForkPoint();
        this.pointCount = branch.getPointCount();
        List<V> list = new ArrayList<>();
        if (withPoints) {
            for (P point : branch.getPoints()) {
                list.add(toView.apply(point));
            }
        }
        this.points = Collections.unmodifiableList(list);
    }

    public int getId() {
        return id;
    }

    /**
     * The branch this one forked from; -1 for branch 0.
     */
    public int getParentId() {
        return parentId;
    }

    /**
     * Index of the branch's first own point. Points before it are the parent's.
     */
    public int getForkPoint() {
        return forkPoint;
    }

    /**
     * Decisions along the branch from the start (own and inherited): the position at its end.
     */
    public int getPointCount() {
        return pointCount;
    }

    /**
     * The branch's own points, from the fork point on, in order.
     */
    public List<V> getPoints() {
        return points;
    }
}
