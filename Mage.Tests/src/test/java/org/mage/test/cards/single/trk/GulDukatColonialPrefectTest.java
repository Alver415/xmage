package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class GulDukatColonialPrefectTest extends CardTestPlayerBase {

    @Test
    public void test_EndStep_DoubleLifeLoss() {
        // At the beginning of each end step, each opponent loses life equal to the life that player lost this turn.
        // You gain life equal to the life lost this way.
        addCard(Zone.BATTLEFIELD, playerA, "Gul Dukat, Colonial Prefect");
        addCard(Zone.BATTLEFIELD, playerA, "Mountain");
        addCard(Zone.HAND, playerA, "Lightning Bolt");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertLife(playerB, 20 - 3 - 3);
        assertLife(playerA, 20 + 3);
    }
}
