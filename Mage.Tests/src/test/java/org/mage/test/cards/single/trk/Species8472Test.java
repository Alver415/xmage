package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class Species8472Test extends CardTestPlayerBase {

    @Test
    public void test_Etb_GainLifePerDifferentlyNamedLand() {
        // Strange new worlds -- When this creature enters, you gain life equal to the number of differently named
        // lands you control.
        addCard(Zone.HAND, playerA, "Species 8472");
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 4);
        addCard(Zone.BATTLEFIELD, playerA, "Island");
        addCard(Zone.BATTLEFIELD, playerA, "Mountain");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Species 8472");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, "Species 8472", 1);
        assertLife(playerA, 20 + 3);
    }
}
