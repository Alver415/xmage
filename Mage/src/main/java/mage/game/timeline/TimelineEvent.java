package mage.game.timeline;

/**
 * A change of a game's timeline, see GameTimeline.addListener.
 */
public final class TimelineEvent {

    public enum Kind {
        /**
         * A decision was made: the point is on the branch, and the position is after it.
         */
        POINT_ADDED,
        /**
         * A player decided differently after a seek: a new branch, sent before its first point.
         */
        BRANCH_ADDED,
        /**
         * A seek was accepted: the game is going to the position. Game updates stop until SEEK_DONE.
         */
        SEEK_STARTED,
        /**
         * The game is at the position and goes on from there: send the whole game again.
         */
        SEEK_DONE
    }

    private final Kind kind;
    private final TimelineBranch branch;
    private final TimelinePoint point;
    private final TimelinePosition position;

    TimelineEvent(Kind kind, TimelineBranch branch, TimelinePoint point, TimelinePosition position) {
        this.kind = kind;
        this.branch = branch;
        this.point = point;
        this.position = position;
    }

    public Kind getKind() {
        return kind;
    }

    /**
     * The branch of the point (POINT_ADDED) or the new branch (BRANCH_ADDED); null otherwise.
     */
    public TimelineBranch getBranch() {
        return branch;
    }

    /**
     * POINT_ADDED: the new point; null otherwise.
     */
    public TimelinePoint getPoint() {
        return point;
    }

    /**
     * Where the game is (POINT_ADDED, SEEK_DONE) or is going (SEEK_STARTED); null for BRANCH_ADDED.
     */
    public TimelinePosition getPosition() {
        return position;
    }

    @Override
    public String toString() {
        return kind + (branch == null ? "" : " " + branch) + (point == null ? "" : " " + point)
                + (position == null ? "" : " at " + position);
    }
}
