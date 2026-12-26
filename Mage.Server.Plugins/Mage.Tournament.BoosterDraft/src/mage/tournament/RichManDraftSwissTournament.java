package mage.tournament;

import mage.game.draft.Draft;
import mage.game.draft.DraftOptions;
import mage.game.draft.RichManBoosterDraft;
import mage.game.tournament.TournamentSwiss;
import mage.game.tournament.TournamentOptions;

/**
 * @author glee-
 */
public class RichManDraftSwissTournament extends TournamentSwiss {

    public RichManDraftSwissTournament(TournamentOptions options) {
        super(options);
    }

    @Override
    protected Draft createDraft() {
        return new RichManBoosterDraft((DraftOptions) options.getLimitedOptions(), getSets());
    }
}
