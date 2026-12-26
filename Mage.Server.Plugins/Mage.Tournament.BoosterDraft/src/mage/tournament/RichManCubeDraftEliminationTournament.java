package mage.tournament;

import mage.game.draft.Draft;
import mage.game.draft.DraftOptions;
import mage.game.draft.RichManCubeBoosterDraft;
import mage.game.tournament.TournamentSingleElimination;
import mage.game.tournament.TournamentOptions;

/**
 * @author spjspj
 */
public class RichManCubeDraftEliminationTournament extends TournamentSingleElimination {

    public RichManCubeDraftEliminationTournament(TournamentOptions options) {
        super(options);
    }

    @Override
    protected Draft createDraft() {
        return new RichManCubeBoosterDraft((DraftOptions) options.getLimitedOptions(), getSets());
    }
}
