package mage.tournament;

import mage.game.draft.Draft;
import mage.game.draft.DraftOptions;
import mage.game.draft.RandomBoosterDraft;
import mage.game.tournament.TournamentSingleElimination;
import mage.game.tournament.TournamentOptions;

/**
 * @author BetaSteward_at_googlemail.com
 */
public class RandomBoosterDraftEliminationTournament extends TournamentSingleElimination {

    public RandomBoosterDraftEliminationTournament(TournamentOptions options) {
        super(options);
    }

    @Override
    protected Draft createDraft() {
        return new RandomBoosterDraft((DraftOptions) options.getLimitedOptions(), getSets());
    }
}
