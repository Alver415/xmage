package mage.tournament;

import mage.game.draft.Draft;
import mage.game.draft.DraftOptions;
import mage.game.draft.ReshuffledBoosterDraft;
import mage.game.tournament.TournamentSwiss;
import mage.game.tournament.TournamentOptions;

public class ReshuffledBoosterDraftSwissTournament extends TournamentSwiss {

    public ReshuffledBoosterDraftSwissTournament(TournamentOptions options) {
        super(options);
    }

    @Override
    protected Draft createDraft() {
        return new ReshuffledBoosterDraft((DraftOptions) options.getLimitedOptions(), getSets());
    }
}
