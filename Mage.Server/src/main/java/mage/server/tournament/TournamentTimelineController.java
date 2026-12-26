package mage.server.tournament;

import mage.game.Game;
import mage.game.events.Listener;
import mage.game.events.TableEvent;
import mage.game.timeline.GameTimeline;
import mage.game.timeline.TimelineEvent;
import mage.game.timeline.TimelinePosition;
import mage.game.timeline.TournamentPoint;
import mage.game.timeline.TournamentTimeline;
import mage.game.tournament.Tournament;
import mage.game.tournament.TournamentPlayer;
import mage.server.managers.ManagerFactory;
import mage.view.TimelineEventView;
import mage.view.TimelineSeekStatus;
import mage.view.TimelineView;
import mage.view.TournamentPointView;

import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Lets the players of a tournament with a timeline (TournamentOptions.timelineEnabled) hold it and go back and forth, and
 * tells them about every change.
 * <p>
 * How: only the player who holds the tournament goes somewhere, so the others are asked once, for the hold. During the
 * tournament's game it is held as soon as the game is, and the other way round.
 */
class TournamentTimelineController {

    private final ManagerFactory managerFactory;
    private final Tournament tournament;
    private final TournamentTimeline timeline;
    private final Map<UUID, TournamentSession> sessions; // by player

    private UUID holdRequestedBy; // player who waits for the others to accept a hold
    private final Set<UUID> playersToAccept = new HashSet<>();
    private volatile Game game; // the one the tournament is in

    TournamentTimelineController(ManagerFactory managerFactory, Tournament tournament, Map<UUID, TournamentSession> sessions) {
        this.managerFactory = managerFactory;
        this.tournament = tournament;
        this.timeline = tournament.getTimeline();
        this.sessions = sessions;
        timeline.addListener(this::timelineChanged);
    }

    synchronized TimelineView<TournamentPointView> getView(UUID playerId) {
        int seat = requireSeat(playerId);
        return timeline.inspect(t -> new TimelineView<>(t, point -> new TournamentPointView(point, seat), holdRequestedBy, null));
    }

    TimelineSeekStatus hold(UUID userId, UUID playerId, boolean hold) {
        requireSeat(playerId);
        if (!hold) {
            timeline.release(playerId);
            return TimelineSeekStatus.STARTED;
        }
        Game current = game;
        if (current != null) {
            TimelineSeekStatus status = managerFactory.gameManager().holdTimeline(current.getId(), userId, true); // it asks the others
            if (status == TimelineSeekStatus.STARTED) {
                // at once, so the player can go somewhere now: gameTimelineChanged can come later
                timeline.hold(playerId);
                if (current.getTimeline().getHeldBy() == null) {
                    timeline.release(null); // the game was released meanwhile
                }
            }
            return status;
        }
        synchronized (this) {
            if (timeline.getHeldBy() != null) {
                throw new IllegalStateException("The tournament is held already");
            }
            if (holdRequestedBy != null) {
                throw new IllegalStateException("Another request waits for the players to accept it");
            }
            for (TournamentPlayer player : tournament.getPlayers()) {
                if (player.getPlayer().isHuman() && !player.hasQuit() && !player.getPlayer().getId().equals(playerId)) {
                    playersToAccept.add(player.getPlayer().getId());
                }
            }
            if (!playersToAccept.isEmpty()) {
                holdRequestedBy = playerId;
                broadcast(TimelineEventView.seekRequested(null, playerId));
                return TimelineSeekStatus.WAITING_FOR_PERMISSION;
            }
        }
        timeline.hold(playerId);
        return TimelineSeekStatus.STARTED;
    }

    synchronized void answerHold(UUID playerId, boolean accept) {
        if (!playersToAccept.contains(playerId)) {
            return; // it was denied already, or dropped
        }
        if (accept) {
            accept(playerId);
        } else {
            dropRequest(playerId);
        }
    }

    private void accept(UUID playerId) {
        playersToAccept.remove(playerId);
        if (playersToAccept.isEmpty() && holdRequestedBy != null) {
            UUID requestedBy = holdRequestedBy;
            holdRequestedBy = null;
            timeline.hold(requestedBy);
        }
    }

    private void dropRequest(UUID deniedBy) {
        UUID requestedBy = holdRequestedBy;
        holdRequestedBy = null;
        playersToAccept.clear();
        broadcast(TimelineEventView.seekDenied(null, requestedBy, deniedBy));
    }

    synchronized void seek(UUID playerId, TimelinePosition position) {
        requireSeat(playerId);
        UUID heldBy = timeline.getHeldBy();
        if (heldBy == null) {
            throw new IllegalStateException("Hold the tournament first, to go back or forward");
        }
        if (!heldBy.equals(playerId)) {
            throw new IllegalStateException("Another player holds the tournament: only they go back or forward meanwhile");
        }
        Game current = game;
        GameTimeline gameTimeline = current == null ? null : current.getTimeline();
        if (timeline.isSeeking() || gameTimeline != null && gameTimeline.isSeeking()) {
            throw new IllegalStateException("The tournament is already going back or forward");
        }
        timeline.seek(position);
    }

    /**
     * A player left: nobody waits for them
     */
    synchronized void playerQuit(UUID playerId) {
        if (playerId.equals(holdRequestedBy)) {
            dropRequest(null);
        } else {
            accept(playerId);
        }
        if (playerId.equals(timeline.getHeldBy())) {
            timeline.release(null);
        }
    }

    // the player's place in the tournament's order
    private int requireSeat(UUID playerId) {
        if (tournament.getEndTime() != null) {
            throw new IllegalStateException("The tournament is over");
        }
        int seat = 0;
        for (TournamentPlayer player : tournament.getPlayers()) {
            if (player.getPlayer().getId().equals(playerId) && !player.hasQuit()) {
                return seat;
            }
            seat++;
        }
        throw new IllegalStateException("Only the tournament's players can do that");
    }

    private void timelineChanged(TimelineEvent<TournamentPoint> event) {
        int seat = 0;
        for (TournamentPlayer player : tournament.getPlayers()) {
            TournamentSession session = sessions.get(player.getPlayer().getId());
            if (session != null) {
                int playerSeat = seat;
                session.timelineEvent(TimelineEventView.of(event, point -> new TournamentPointView(point, playerSeat)));
            }
            seat++;
        }
        Game current = game;
        if (current == null || current.getTimeline() == null) {
            return;
        }
        if (event.getKind() == TimelineEvent.Kind.HELD) {
            current.getTimeline().hold(event.getPlayerId());
        } else if (event.getKind() == TimelineEvent.Kind.RELEASED) {
            current.getTimeline().release(event.getPlayerId());
        }
    }

    private void broadcast(TimelineEventView<TournamentPointView> event) {
        sessions.values().forEach(session -> session.timelineEvent(event));
    }

    // the tournament's game

    void gameStarted(Game startedGame) {
        game = startedGame;
        startedGame.addTableEventListener((Listener<TableEvent>) event -> {
            if (event.getEventType() == TableEvent.EventType.TIMELINE && game == startedGame) {
                gameTimelineChanged(startedGame.getTimeline(), event.getTimelineEvent().getKind(), event.getTimelineEvent().getPlayerId());
            }
        });
        followHold(startedGame.getTimeline());
    }

    // empty before the game's first decision too: there is nothing to save yet
    Optional<UUID> getGameId() {
        return Optional.ofNullable(game).filter(current -> current.getTimeline() != null).map(Game::getId);
    }

    void gameSuspended() {
        game = null;
    }

    private void gameTimelineChanged(GameTimeline gameTimeline, TimelineEvent.Kind kind, UUID playerId) {
        switch (kind) {
            case HELD:
                timeline.hold(playerId);
                break;
            case RELEASED:
                timeline.release(playerId);
                break;
            default:
                followHold(gameTimeline);
        }
    }

    // a game that begins or goes on in a held tournament waits too
    private void followHold(GameTimeline gameTimeline) {
        UUID heldBy = timeline.getHeldBy();
        if (gameTimeline != null && heldBy != null) {
            gameTimeline.hold(heldBy);
        }
    }
}
