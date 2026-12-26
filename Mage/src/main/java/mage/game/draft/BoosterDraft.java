package mage.game.draft;

import mage.cards.Card;
import mage.cards.ExpansionSet;
import mage.util.ObjectIds;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Everybody opens a booster, takes a card from it and passes it on, until the boosters are empty.
 *
 * @author BetaSteward_at_googlemail.com
 */
public class BoosterDraft extends DraftImpl {

    public BoosterDraft(DraftOptions options, List<ExpansionSet> sets) {
        super(options, sets);
    }

    @Override
    public void openBoosters() {
        if (timeline.isOpen()) {
            return;
        }
        List<List<List<Card>>> boosters = new ArrayList<>();
        int picks = 0;
        // all of them at once: what is picked before never changes what a later one has
        try (ObjectIds.Scope ignored = timeline.use("boosters")) {
            for (int round = 1; round <= numberBoosters; round++) {
                List<List<Card>> opened = new ArrayList<>();
                for (int seat = 0; seat < players.size(); seat++) {
                    opened.add(openBooster(round));
                }
                boosters.add(opened);
                picks += countPicks(opened);
            }
        }
        timeline.open(boosters, picks, true);
    }

    /**
     * Opens one booster of a round (1 for the first)
     */
    protected List<Card> openBooster(int round) {
        return draftCube != null ? draftCube.createBooster() : sets.get(round - 1).createBooster();
    }

    // a round is over as soon as someone has no card to take
    private static int countPicks(List<List<Card>> boosters) {
        return boosters.stream().mapToInt(List::size).min().orElse(0);
    }

    @Override
    protected List<List<Card>> getBoosters(int pick) {
        int round = 0;
        int passed = pick; // how often the boosters of this round were passed
        while (passed >= countPicks(timeline.getBoosters().get(round))) {
            passed -= countPicks(timeline.getBoosters().get(round));
            round++;
        }
        boosterNum = round + 1;
        cardNum = passed + 1;

        List<List<Card>> opened = timeline.getBoosters().get(round);
        int seats = opened.size();
        Set<UUID> picked = new HashSet<>();
        for (int seat = 0; seat < seats; seat++) {
            timeline.getPicks(seat).forEach(card -> picked.add(card.getId()));
        }
        List<List<Card>> boosters = new ArrayList<>();
        for (int seat = 0; seat < seats; seat++) {
            // pass booster order: left -> right -> left; a player sits to the left of the one who joined after them
            int from = Math.floorMod(round % 2 == 0 ? seat + passed : seat - passed, seats);
            List<Card> booster = new ArrayList<>(opened.get(from));
            booster.removeIf(card -> picked.contains(card.getId()));
            boosters.add(booster);
        }
        return boosters;
    }
}
