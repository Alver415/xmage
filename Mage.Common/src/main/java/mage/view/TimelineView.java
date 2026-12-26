package mage.view;

import mage.game.timeline.Timeline;
import mage.game.timeline.TimelineBranch;
import mage.game.timeline.TimelinePosition;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * The whole history of a game with a timeline (MatchOptions.timelineEnabled), or of a tournament with one
 * (TournamentOptions.timelineEnabled): a tree of branches of decisions.
 * <p>
 * A position (TimelinePosition) is a branch and a point: the number of decisions made before the moment, from the
 * start along the branch. Point n is just before decision n; the branch's pointCount is its end. Seek to any position
 * from firstSeekablePoint on (MageServer.gameSeekTimeline, tournamentSeekTimeline); deciding differently there starts a
 * new branch, and the old future stays as it was. GAME_TIMELINE and TOURNAMENT_TIMELINE callbacks (TimelineEventView)
 * keep a copy up to date.
 *
 * @param <V> a decision: TimelinePointView in a game, TournamentPointView in a tournament
 */
public class TimelineView<V extends Serializable> implements Serializable {

    private static final long serialVersionUID = 1L;

    private final List<TimelineBranchView<V>> branches;
    private final TimelinePosition position;
    private final boolean seeking;
    private final int firstSeekablePoint;
    private final UUID seekRequestedBy;
    private final TimelinePosition seekRequested;
    private final UUID heldBy;

    /**
     * Call with the timeline locked (Timeline.inspect).
     *
     * @param toView          makes the view of a point
     * @param seekRequestedBy player asking the others to accept a seek, or null
     * @param seekRequested   the position asked for, or null
     */
    public <P> TimelineView(Timeline<P, ?> timeline, Function<? super P, V> toView, UUID seekRequestedBy, TimelinePosition seekRequested) {
        List<TimelineBranchView<V>> list = new ArrayList<>();
        for (TimelineBranch<P> branch : timeline.getBranches()) {
            list.add(new TimelineBranchView<>(branch, toView, true));
        }
        this.branches = Collections.unmodifiableList(list);
        this.position = timeline.getPosition();
        this.seeking = timeline.isSeeking();
        this.firstSeekablePoint = timeline.getFirstSeekablePoint();
        this.seekRequestedBy = seekRequestedBy;
        this.seekRequested = seekRequested;
        this.heldBy = timeline.getHeldBy();
    }

    /**
     * All branches, in the order they were made: branch 0 first, a parent before its children.
     */
    public List<TimelineBranchView<V>> getBranches() {
        return branches;
    }

    /**
     * Where it is now; during a seek, where it is going.
     */
    public TimelinePosition getPosition() {
        return position;
    }

    /**
     * True while it goes to a position: updates resume with a SEEK_DONE event.
     */
    public boolean isSeeking() {
        return seeking;
    }

    /**
     * Earliest point a seek can go to (a game's decisions before the first turn, like mulligans, can't be gone back
     * to); -1 while there is none.
     */
    public int getFirstSeekablePoint() {
        return firstSeekablePoint;
    }

    /**
     * Player whose seek waits for the other players to accept it, or null.
     */
    public UUID getSeekRequestedBy() {
        return seekRequestedBy;
    }

    /**
     * Position of the seek waiting for acceptance, or null (none, or a hold waits for it).
     */
    public TimelinePosition getSeekRequested() {
        return seekRequested;
    }

    /**
     * Player holding it (MageServer.gameHoldTimeline, tournamentHoldTimeline), or null.
     */
    public UUID getHeldBy() {
        return heldBy;
    }
}
