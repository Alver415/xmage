package mage.game.draft;

import mage.cards.Card;
import mage.cards.ExpansionSet;
import mage.game.draft.DraftCube.CardIdentity;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Everybody opens a new booster for each pick, with none of the cube's cards that were picked before.
 *
 * @author spjspj
 */
public class RichManCubeBoosterDraft extends RichManBoosterDraft {

    public RichManCubeBoosterDraft(DraftOptions options, List<ExpansionSet> sets) {
        super(options, sets);
    }

    @Override
    protected List<List<Card>> getBoosters(int pick) {
        Map<String, CardIdentity> cardsInCube = new LinkedHashMap<>();
        for (CardIdentity card : draftCube.getCubeCards()) {
            cardsInCube.put(card.getName(), card);
        }
        draftCube.leftCubeCards.clear();
        draftCube.leftCubeCards.addAll(draftCube.getCubeCards());
        for (int seat = 0; seat < players.size(); seat++) {
            for (Card card : timeline.getPicks(seat)) {
                draftCube.removeFromLeftCards(cardsInCube.get(card.getName()));
            }
        }
        return super.getBoosters(pick);
    }

    @Override
    protected List<Card> openBooster() {
        return draftCube.createBooster();
    }
}
