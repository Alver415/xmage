package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class DeliverFromChaosTest extends CardTestPlayerBase {

    @Test
    public void test_ExileCreature_CreateBorgTokensEqualToManaValue() {
        // Exile target artifact or creature. Create X 1/1 colorless Borg artifact creature tokens, where X is that
        // permanent's mana value.
        addCard(Zone.HAND, playerA, "Deliver from Chaos");
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 3);
        addCard(Zone.BATTLEFIELD, playerA, "Swamp", 2);
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant"); // mv 4

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Deliver from Chaos", "Hill Giant");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertExileCount(playerB, "Hill Giant", 1);
        assertPermanentCount(playerA, "Borg Token", 4);
    }
}
