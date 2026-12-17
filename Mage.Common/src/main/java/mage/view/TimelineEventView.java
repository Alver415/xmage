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
         * A player decided differently after a seek: branch is new (no points yet; its first point follows).
         */
        BRANCH_ADDED,
        /**
         * A player asks to seek to position: the other human players must accept (PlayerAction
         * ADD_PERMISSION_TO_ROLLBACK_TURN) or one denies it (DENY_PERMISSION_TO_ROLLBACK_TURN). requestedBy says who.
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
        SEEK_DONE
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
     * From an engine event: POINT_ADDED, BRANCH_ADDED, SEEK_STARTED or SEEK_DONE.
     */
    public static TimelineEventView of(UUID gameId, TimelineEvent event) {
        switch (event.getKind()) {
            case POINT_ADDED:
                return new TimelineEventView(gameId, Kind.POINT_ADDED, event.getBranch().getId(), null,
                        new TimelinePointView(event.getPoint()), event.getPosition(), null, null);
            case BRANCH_ADDED:
                return new TimelineEventView(gameId, Kind.BRANCH_ADDED, event.getBranch().getId(),
                        new TimelineBranchView(event.getBranch(), false), null, null, null, null);
            case SEEK_STARTED:
                return new TimelineEventView(gameId, Kind.SEEK_STARTED, -1, null, null, event.getPosition(), null, null);
            case SEEK_DONE:
                return new TimelineEventView(gameId, Kind.SEEK_DONE, -1, null, null, event.getPosition(), null, null);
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
     * POINT_ADDED: branch of the point; BRANCH_ADDED: the new branch; -1 otherwise.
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
     * POINT_ADDED: the new point; null otherwise.
     */
    public TimelinePointView getPoint() {
        return point;
    }

    /**
     * POINT_ADDED, SEEK_DONE: where the game is; SEEK_REQUESTED, SEEK_DENIED, SEEK_STARTED: the target.
     */
    public TimelinePosition getPosition() {
        return position;
    }

    /**
     * SEEK_REQUESTED, SEEK_DENIED: player who asked.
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
