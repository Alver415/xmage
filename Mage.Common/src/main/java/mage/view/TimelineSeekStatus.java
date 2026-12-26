package mage.view;

/**
 * Answer to MageServer.gameSeekTimeline, gameHoldTimeline and tournamentHoldTimeline.
 */
public enum TimelineSeekStatus {
    /**
     * The game goes to the position now (SEEK_STARTED, then SEEK_DONE).
     */
    STARTED,
    /**
     * The other human players were asked to accept (SEEK_REQUESTED): the seek starts when they all have, or is
     * dropped when one denies it (SEEK_DENIED).
     */
    WAITING_FOR_PERMISSION
}
