package mage.view;

import mage.game.timeline.TimelineEvent;
import mage.game.timeline.TimelinePosition;

import java.io.Serializable;
import java.util.UUID;
import java.util.function.Function;

/**
 * A change of a game's or tournament's timeline, sent to its players and a game's watchers with the GAME_TIMELINE or
 * TOURNAMENT_TIMELINE callback. Applying them in order to a TimelineView (MageServer.gameGetTimeline,
 * tournamentGetTimeline) keeps it up to date.
 *
 * @param <V> a decision, see TimelineView
 */
public class TimelineEventView<V extends Serializable> implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Kind {
        /**
         * A decision was made: point is the new last point of branch branchId, position is after it.
         */
        POINT_ADDED,
        /**
         * Only in a game: it went on from a point to its next decision: point is that point of branch branchId again, with what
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
         * A player asks to seek to position, or to hold (position null, see HELD): the other human players must accept
         * or one denies it, in a game with the PlayerAction ADD_PERMISSION_TO_ROLLBACK_TURN or
         * DENY_PERMISSION_TO_ROLLBACK_TURN, in a tournament with MageServer.tournamentAnswerHold. requestedBy says who.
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
         * back and forth without asking anyone (MageServer.gameHoldTimeline, tournamentHoldTimeline).
         */
        HELD,
        /**
         * The hold is over, ended by player requestedBy (null: the game ended it): the game goes on from where it is.
         */
        RELEASED
    }

    private final Kind kind;
    private final int branchId;
    private final TimelineBranchView<V> branch;
    private final V point;
    private final TimelinePosition position;
    private final UUID requestedBy;
    private final UUID deniedBy;

    private TimelineEventView(Kind kind, int branchId, TimelineBranchView<V> branch, V point, TimelinePosition position,
                              UUID requestedBy, UUID deniedBy) {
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
     *
     * @param toView makes the view of a point
     */
    public static <P, V extends Serializable> TimelineEventView<V> of(TimelineEvent<P> event, Function<? super P, V> toView) {
        switch (event.getKind()) {
            case POINT_ADDED:
                return new TimelineEventView<>(Kind.POINT_ADDED, event.getBranch().getId(), null,
                        toView.apply(event.getPoint()), event.getPosition(), null, null);
            case POINT_COMPLETED:
                return new TimelineEventView<>(Kind.POINT_COMPLETED, event.getBranch().getId(), null,
                        toView.apply(event.getPoint()), null, null, null);
            case BRANCH_ADDED:
                return new TimelineEventView<>(Kind.BRANCH_ADDED, event.getBranch().getId(),
                        new TimelineBranchView<>(event.getBranch(), toView, false), null, null, null, null);
            case MOVED:
                return new TimelineEventView<>(Kind.MOVED, event.getBranch().getId(), null, null, event.getPosition(), null, null);
            case SEEK_STARTED:
                return new TimelineEventView<>(Kind.SEEK_STARTED, -1, null, null, event.getPosition(), null, null);
            case SEEK_DONE:
                return new TimelineEventView<>(Kind.SEEK_DONE, -1, null, null, event.getPosition(), null, null);
            case HELD:
                return new TimelineEventView<>(Kind.HELD, -1, null, null, null, event.getPlayerId(), null);
            case RELEASED:
                return new TimelineEventView<>(Kind.RELEASED, -1, null, null, null, event.getPlayerId(), null);
            default:
                throw new IllegalArgumentException("unknown timeline event " + event);
        }
    }

    public static <V extends Serializable> TimelineEventView<V> seekRequested(TimelinePosition position, UUID requestedBy) {
        return new TimelineEventView<>(Kind.SEEK_REQUESTED, -1, null, null, position, requestedBy, null);
    }

    public static <V extends Serializable> TimelineEventView<V> seekDenied(TimelinePosition position, UUID requestedBy, UUID deniedBy) {
        return new TimelineEventView<>(Kind.SEEK_DENIED, -1, null, null, position, requestedBy, deniedBy);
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
    public TimelineBranchView<V> getBranch() {
        return branch;
    }

    /**
     * POINT_ADDED: the new point; POINT_COMPLETED: the point with its log after; null otherwise.
     */
    public V getPoint() {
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
