package mage.tournament;

import mage.game.draft.Draft;
import mage.game.draft.DraftOptions;
import mage.game.draft.RichManBoosterDraft;
import mage.game.tournament.TournamentSingleElimination;
import mage.game.tournament.TournamentOptions;

/**
 * @author spjspj
 */
public class RichManDraftEliminationTournament extends TournamentSingleElimination {

    public RichManDraftEliminationTournament(TournamentOptions options) {
        super(options);
    }

    @Override
    protected Draft createDraft() {
        return new RichManBoosterDraft((DraftOptions) options.getLimitedOptions(), getSets());
    }
}
