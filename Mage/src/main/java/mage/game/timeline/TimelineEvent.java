package mage.game.timeline;

import java.util.UUID;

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
         * The game went on from the point to its next decision (or a seek started): the point again, with what the
         * game logged after it (TimelinePoint.getLogAfter). Sent only when it logged something.
         */
        POINT_COMPLETED,
        /**
         * A player decided differently after a seek: a new branch, sent before its first point.
         */
        BRANCH_ADDED,
        /**
         * A decision made after a seek was one already recorded there: the game follows that branch on (the one it
         * went back on, or one that forked from it there), and the position is after the decision. No point is added.
         */
        MOVED,
        /**
         * A seek was accepted: the game is going to the position. Game updates stop until SEEK_DONE.
         */
        SEEK_STARTED,
        /**
         * The game is at the position and goes on from there: send the whole game again.
         */
        SEEK_DONE,
        /**
         * A player holds the game (GameTimeline.hold): it stops before its next decision until released. The player is
         * the one holding it.
         */
        HELD,
        /**
         * The hold is over: the game goes on from where it is. The player is the one who released it, null if the game
         * did (it ended).
         */
        RELEASED
    }

    private final Kind kind;
    private final TimelineBranch branch;
    private final TimelinePoint point;
    private final TimelinePosition position;
    private final UUID playerId;

    TimelineEvent(Kind kind, TimelineBranch branch, TimelinePoint point, TimelinePosition position) {
        this(kind, branch, point, position, null);
    }

    TimelineEvent(Kind kind, TimelineBranch branch, TimelinePoint point, TimelinePosition position, UUID playerId) {
        this.kind = kind;
        this.branch = branch;
        this.point = point;
        this.position = position;
        this.playerId = playerId;
    }

    /**
     * HELD: the player holding the game; RELEASED: the player who released it (null: the game did); null otherwise.
     */
    public UUID getPlayerId() {
        return playerId;
    }

    public Kind getKind() {
        return kind;
    }

    /**
     * The branch of the point (POINT_ADDED, POINT_COMPLETED) or the new branch (BRANCH_ADDED); null otherwise.
     */
    public TimelineBranch getBranch() {
        return branch;
    }

    /**
     * POINT_ADDED: the new point; POINT_COMPLETED: the point with its log after; null otherwise.
     */
    public TimelinePoint getPoint() {
        return point;
    }

    /**
     * Where the game is (POINT_ADDED, MOVED, SEEK_DONE) or is going (SEEK_STARTED); null for BRANCH_ADDED,
     * POINT_COMPLETED, HELD and RELEASED.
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
