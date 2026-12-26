package mage.tournament;

import mage.game.draft.Draft;
import mage.game.draft.DraftOptions;
import mage.game.draft.BoosterDraft;
import mage.game.tournament.TournamentSwiss;
import mage.game.tournament.TournamentOptions;

/**
 * @author BetaSteward_at_googlemail.com
 */
public class BoosterDraftSwissTournament extends TournamentSwiss {

    public BoosterDraftSwissTournament(TournamentOptions options) {
        super(options);
    }

    @Override
    protected Draft createDraft() {
        return new BoosterDraft((DraftOptions) options.getLimitedOptions(), getSets());
    }
}
