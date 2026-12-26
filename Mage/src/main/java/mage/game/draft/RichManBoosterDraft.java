package mage.game.draft;

import mage.cards.Card;
import mage.cards.ExpansionSet;
import mage.util.ObjectIds;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Everybody opens a new booster for each pick.
 *
 * @author spjspj
 */
public class RichManBoosterDraft extends DraftImpl {

    private static final int PICKS = 36;

    // custom timeouts per pick on profi timing
    protected int[] customProfiTimes = {70, 70, 70, 70, 70, 70, 70, 70, 70, 70, 60, 60, 60, 60, 60, 60, 60, 60, 60, 60, 60, 50, 50, 50, 50, 50, 50, 50, 50, 50, 50, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40};

    public RichManBoosterDraft(DraftOptions options, List<ExpansionSet> sets) {
        super(options, sets);
    }

    @Override
    public void openBoosters() {
        if (!timeline.isOpen()) {
            timeline.open(Collections.emptyList(), PICKS, true); // they are opened pick by pick
        }
    }

    @Override
    protected List<List<Card>> getBoosters(int pick) {
        boosterNum = 1;
        cardNum = pick + 1;
        List<List<Card>> boosters = new ArrayList<>();
        // the same boosters whenever the draft gets to this pick
        try (ObjectIds.Scope ignored = timeline.use("booster " + pick)) {
            for (int seat = 0; seat < players.size(); seat++) {
                boosters.add(openBooster());
            }
        }
        return boosters;
    }

    /**
     * Opens one booster for the current pick
     */
    protected List<Card> openBooster() {
        return sets.get((cardNum - 1) % sets.size()).createBooster();
    }

    @Override
    protected int getTimingPickTimeout() {
        int cardNum = Math.min(PICKS, this.cardNum);

        // richman uses custom times
        return (int) Math.ceil(customProfiTimes[cardNum - 1] * timing.getCustomTimeoutFactor());
    }
}
