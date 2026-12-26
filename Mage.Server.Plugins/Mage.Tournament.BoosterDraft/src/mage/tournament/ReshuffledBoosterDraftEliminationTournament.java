package mage.tournament;

import mage.game.draft.Draft;
import mage.game.draft.DraftOptions;
import mage.game.draft.ReshuffledBoosterDraft;
import mage.game.tournament.TournamentSingleElimination;
import mage.game.tournament.TournamentOptions;

public class ReshuffledBoosterDraftEliminationTournament extends TournamentSingleElimination {

    public ReshuffledBoosterDraftEliminationTournament(TournamentOptions options) {
        super(options);
    }

    @Override
    protected Draft createDraft() {
        return new ReshuffledBoosterDraft((DraftOptions) options.getLimitedOptions(), getSets());
    }
}
