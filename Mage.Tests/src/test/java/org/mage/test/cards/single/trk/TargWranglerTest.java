package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class TargWranglerTest extends CardTestPlayerBase {

    private static final String wrangler = "Targ Wrangler";

    @Test
    public void test_Attacked_SacrificeNonland() {
        // At the beginning of your end step, if this creature attacked this turn, sacrifice a nonland permanent.
        addCard(Zone.BATTLEFIELD, playerA, wrangler);
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");

        attack(1, playerA, wrangler);
        setChoice(playerA, "Grizzly Bears"); // sacrifice

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertLife(playerB, 20 - 5);
        assertGraveyardCount(playerA, "Grizzly Bears", 1);
        assertPermanentCount(playerA, wrangler, 1);
    }

    @Test
    public void test_NoAttack_NoSacrifice() {
        addCard(Zone.BATTLEFIELD, playerA, wrangler);
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertPermanentCount(playerA, wrangler, 1);
    }
}
