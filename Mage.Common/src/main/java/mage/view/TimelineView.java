package mage.view;

import mage.game.timeline.GameTimeline;
import mage.game.timeline.TimelineBranch;
import mage.game.timeline.TimelinePosition;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * The whole history of a game with a timeline (MatchOptions.timelineEnabled): a tree of branches of decisions.
 * <p>
 * A position (TimelinePosition) is a branch and a point: the number of decisions made before the moment, from the
 * start of the game along the branch. Point n is just before decision n; the branch's pointCount is its end. Seek
 * to any position from firstSeekablePoint on (MageServer.gameSeekTimeline); deciding differently there starts a new
 * branch, and the old future stays as it was. GAME_TIMELINE callbacks (TimelineEventView) keep a copy up to date.
 */
public class TimelineView implements Serializable {

    private static final long serialVersionUID = 1L;

    private final UUID gameId;
    private final List<TimelineBranchView> branches;
    private final TimelinePosition position;
    private final boolean seeking;
    private final int firstSeekablePoint;
    private final UUID seekRequestedBy;
    private final TimelinePosition seekRequested;
    private final UUID heldBy;

    /**
     * Call with the timeline locked (GameTimeline.inspect).
     *
     * @param seekRequestedBy player asking the others to accept a seek, or null
     * @param seekRequested   the position asked for, or null
     */
    public TimelineView(UUID gameId, GameTimeline timeline, UUID seekRequestedBy, TimelinePosition seekRequested) {
        this.gameId = gameId;
        List<TimelineBranchView> list = new ArrayList<>();
        for (TimelineBranch branch : timeline.getBranches()) {
            list.add(new TimelineBranchView(branch, true));
        }
        this.branches = Collections.unmodifiableList(list);
        this.position = timeline.getPosition();
        this.seeking = timeline.isSeeking();
        this.firstSeekablePoint = timeline.getFirstSeekablePoint();
        this.seekRequestedBy = seekRequestedBy;
        this.seekRequested = seekRequested;
        this.heldBy = timeline.getHeldBy();
    }

    public UUID getGameId() {
        return gameId;
    }

    /**
     * All branches, in the order they were made: branch 0 first, a parent before its children.
     */
    public List<TimelineBranchView> getBranches() {
        return branches;
    }

    /**
     * Where the game is now; during a seek, where it is going.
     */
    public TimelinePosition getPosition() {
        return position;
    }

    /**
     * True while the game goes to a position: game updates resume with a SEEK_DONE event.
     */
    public boolean isSeeking() {
        return seeking;
    }

    /**
     * Earliest point a seek can go to (decisions before the first turn, like mulligans, can't be gone back to);
     * -1 until the first turn starts.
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
     * Player holding the game (MageServer.gameHoldTimeline), or null.
     */
    public UUID getHeldBy() {
        return heldBy;
    }
}
