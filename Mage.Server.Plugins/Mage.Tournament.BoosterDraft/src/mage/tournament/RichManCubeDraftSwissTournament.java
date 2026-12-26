package mage.tournament;

import mage.game.draft.Draft;
import mage.game.draft.DraftOptions;
import mage.game.draft.RichManCubeBoosterDraft;
import mage.game.tournament.TournamentSwiss;
import mage.game.tournament.TournamentOptions;

/**
 * @author glee-
 */
public class RichManCubeDraftSwissTournament extends TournamentSwiss {

    public RichManCubeDraftSwissTournament(TournamentOptions options) {
        super(options);
    }

    @Override
    protected Draft createDraft() {
        return new RichManCubeBoosterDraft((DraftOptions) options.getLimitedOptions(), getSets());
    }
}
