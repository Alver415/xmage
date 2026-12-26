

package mage.game.tournament;

import mage.game.events.TableEvent;

/**
 * @author BetaSteward_at_googlemail.com
 */
public abstract class TournamentSingleElimination extends TournamentImpl {

    public TournamentSingleElimination(TournamentOptions options) {
        super(options);
    }

    @Override
    protected void playRounds() {
        while (getActivePlayers().size() > 1) {
            // check if some player got killed / disconnected meanwhile and update their state
            tableEventSource.fireTableEvent(TableEvent.EventType.CHECK_STATE_PLAYERS);
            Round round = createRoundRandom();
            playRound(round);
            eliminatePlayers(round);
        }
    }

    private void eliminatePlayers(Round round) {
        for (TournamentPairing pair : round.getPairs()) {
            pair.eliminatePlayers();
        }
    }
}
