package mage.view;

import mage.game.timeline.TimelineEvent;
import mage.game.timeline.TimelinePosition;

import java.io.Serializable;
import java.util.UUID;

/**
 * A change of a game's timeline, sent to its players and watchers with the GAME_TIMELINE callback. Applying them in
 * order to a TimelineView (MageServer.gameGetTimeline) keeps it up to date.
 */
public class TimelineEventView implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Kind {
        /**
         * A decision was made: point is the new last point of branch branchId, position is after it.
         */
        POINT_ADDED,
        /**
         * The game went on from a point to its next decision: point is that point of branch branchId again, with what
         * the game logged after it (logAfter). Sent only when it logged something.
         */
        POINT_COMPLETED,
        /**
         * A player decided differently after a seek: branch is new (no points yet; its first point follows).
         */
        BRANCH_ADDED,
        /**
         * A decision made after a seek was one already recorded there: the game follows branch branchId on (the one it
         * went back on, or one that forked from it there), position is after the decision. No point is added.
         */
        MOVED,
        /**
         * A player asks to seek to position, or to hold the game (position null, see HELD): the other human players
         * must accept (PlayerAction ADD_PERMISSION_TO_ROLLBACK_TURN) or one denies it
         * (DENY_PERMISSION_TO_ROLLBACK_TURN). requestedBy says who.
         */
        SEEK_REQUESTED,
        /**
         * The seek asked by requestedBy was denied (by player deniedBy) or dropped.
         */
        SEEK_DENIED,
        /**
         * The game goes to position. Game updates stop until SEEK_DONE.
         */
        SEEK_STARTED,
        /**
         * The game is at position and plays on from there: a full game update follows.
         */
        SEEK_DONE,
        /**
         * Player requestedBy holds the game: it waits before its next decision, for every player, and requestedBy goes
         * back and forth without asking anyone (MageServer.gameHoldTimeline).
         */
        HELD,
        /**
         * The hold is over, ended by player requestedBy (null: the game ended it): the game goes on from where it is.
         */
        RELEASED
    }

    private final UUID gameId;
    private final Kind kind;
    private final int branchId;
    private final TimelineBranchView branch;
    private final TimelinePointView point;
    private final TimelinePosition position;
    private final UUID requestedBy;
    private final UUID deniedBy;

    private TimelineEventView(UUID gameId, Kind kind, int branchId, TimelineBranchView branch, TimelinePointView point,
                              TimelinePosition position, UUID requestedBy, UUID deniedBy) {
        this.gameId = gameId;
        this.kind = kind;
        this.branchId = branchId;
        this.branch = branch;
        this.point = point;
        this.position = position;
        this.requestedBy = requestedBy;
        this.deniedBy = deniedBy;
    }

    /**
     * From an engine event: POINT_ADDED, POINT_COMPLETED, BRANCH_ADDED, MOVED, SEEK_STARTED, SEEK_DONE, HELD or
     * RELEASED.
     */
    public static TimelineEventView of(UUID gameId, TimelineEvent event) {
        switch (event.getKind()) {
            case POINT_ADDED:
                return new TimelineEventView(gameId, Kind.POINT_ADDED, event.getBranch().getId(), null,
                        new TimelinePointView(event.getPoint()), event.getPosition(), null, null);
            case POINT_COMPLETED:
                return new TimelineEventView(gameId, Kind.POINT_COMPLETED, event.getBranch().getId(), null,
                        new TimelinePointView(event.getPoint()), null, null, null);
            case BRANCH_ADDED:
                return new TimelineEventView(gameId, Kind.BRANCH_ADDED, event.getBranch().getId(),
                        new TimelineBranchView(event.getBranch(), false), null, null, null, null);
            case MOVED:
                return new TimelineEventView(gameId, Kind.MOVED, event.getBranch().getId(), null, null,
                        event.getPosition(), null, null);
            case SEEK_STARTED:
                return new TimelineEventView(gameId, Kind.SEEK_STARTED, -1, null, null, event.getPosition(), null, null);
            case SEEK_DONE:
                return new TimelineEventView(gameId, Kind.SEEK_DONE, -1, null, null, event.getPosition(), null, null);
            case HELD:
                return new TimelineEventView(gameId, Kind.HELD, -1, null, null, null, event.getPlayerId(), null);
            case RELEASED:
                return new TimelineEventView(gameId, Kind.RELEASED, -1, null, null, null, event.getPlayerId(), null);
            default:
                throw new IllegalArgumentException("unknown timeline event " + event);
        }
    }

    public static TimelineEventView seekRequested(UUID gameId, TimelinePosition position, UUID requestedBy) {
        return new TimelineEventView(gameId, Kind.SEEK_REQUESTED, -1, null, null, position, requestedBy, null);
    }

    public static TimelineEventView seekDenied(UUID gameId, TimelinePosition position, UUID requestedBy, UUID deniedBy) {
        return new TimelineEventView(gameId, Kind.SEEK_DENIED, -1, null, null, position, requestedBy, deniedBy);
    }

    public UUID getGameId() {
        return gameId;
    }

    public Kind getKind() {
        return kind;
    }

    /**
     * POINT_ADDED, POINT_COMPLETED: branch of the point; BRANCH_ADDED: the new branch; MOVED: the branch followed; -1 otherwise.
     */
    public int getBranchId() {
        return branchId;
    }

    /**
     * BRANCH_ADDED: the new branch (parent, fork point); null otherwise.
     */
    public TimelineBranchView getBranch() {
        return branch;
    }

    /**
     * POINT_ADDED: the new point; POINT_COMPLETED: the point with its log after; null otherwise.
     */
    public TimelinePointView getPoint() {
        return point;
    }

    /**
     * POINT_ADDED, MOVED, SEEK_DONE: where the game is; SEEK_REQUESTED, SEEK_DENIED, SEEK_STARTED: the target.
     */
    public TimelinePosition getPosition() {
        return position;
    }

    /**
     * SEEK_REQUESTED, SEEK_DENIED: player who asked (position null: to hold the game); HELD: player holding it;
     * RELEASED: player who released it, null if the game did.
     */
    public UUID getRequestedBy() {
        return requestedBy;
    }

    /**
     * SEEK_DENIED: player who denied, null if the request was dropped (the requester left, or the game moved on).
     */
    public UUID getDeniedBy() {
        return deniedBy;
    }
}
