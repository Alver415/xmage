package mage.view;

import mage.game.timeline.TimelineBranch;
import mage.game.timeline.TimelinePoint;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A line of a game's history (see TimelineView). Branch 0 starts with the game; any other one starts at its fork
 * point, where a player decided differently after a seek, and shares the points before it with its parent.
 */
public class TimelineBranchView implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int id;
    private final int parentId;
    private final int forkPoint;
    private final int pointCount;
    private final List<TimelinePointView> points;

    /**
     * @param withPoints false for a branch just added (its points come in POINT_ADDED events)
     */
    public TimelineBranchView(TimelineBranch branch, boolean withPoints) {
        this.id = branch.getId();
        this.parentId = branch.getParentId();
        this.forkPoint = branch.getForkPoint();
        this.pointCount = branch.getPointCount();
        List<TimelinePointView> list = new ArrayList<>();
        if (withPoints) {
            for (TimelinePoint point : branch.getPoints()) {
                list.add(new TimelinePointView(point));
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
     * Decisions along the branch from the start of the game (own and inherited): the position at its end.
     */
    public int getPointCount() {
        return pointCount;
    }

    /**
     * The branch's own points, from the fork point on, in order.
     */
    public List<TimelinePointView> getPoints() {
        return points;
    }
}
