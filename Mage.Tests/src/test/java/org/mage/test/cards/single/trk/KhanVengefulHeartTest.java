package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class KhanVengefulHeartTest extends CardTestPlayerBase {

    private static final String khan = "Khan, Vengeful Heart";

    @Test
    public void test_CastFromExile_SacrificeToDraw() {
        // When Khan enters, you may sacrifice another creature or artifact. If you do, draw two cards.
        // You may cast this card from exile.
        addCard(Zone.EXILED, playerA, khan);
        addCard(Zone.BATTLEFIELD, playerA, "Swamp", 4);
        addCard(Zone.BATTLEFIELD, playerA, "Memnite");
        addCard(Zone.BATTLEFIELD, playerA, "Ornithopter");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, khan);
        setChoice(playerA, true); // sacrifice
        setChoice(playerA, "Memnite"); // sacrificed permanent

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, khan, 1);
        assertGraveyardCount(playerA, "Memnite", 1);
        assertHandCount(playerA, 2);
    }
}
