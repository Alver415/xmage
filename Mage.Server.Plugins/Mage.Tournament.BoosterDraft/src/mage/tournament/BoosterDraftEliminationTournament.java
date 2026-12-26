package mage.tournament;

import mage.game.draft.Draft;
import mage.game.draft.DraftOptions;
import mage.game.draft.BoosterDraft;
import mage.game.tournament.TournamentSingleElimination;
import mage.game.tournament.TournamentOptions;

/**
 * @author BetaSteward_at_googlemail.com
 */
public class BoosterDraftEliminationTournament extends TournamentSingleElimination {

    public BoosterDraftEliminationTournament(TournamentOptions options) {
        super(options);
    }

    @Override
    protected Draft createDraft() {
        return new BoosterDraft((DraftOptions) options.getLimitedOptions(), getSets());
    }
}
