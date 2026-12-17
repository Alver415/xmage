package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class CombadgeTest extends CardTestPlayerBase {

    @Test
    public void test_Cast_CopiesItself() {
        // When you cast this spell, copy it.
        addCard(Zone.HAND, playerA, "Combadge");
        addCard(Zone.BATTLEFIELD, playerA, "Island", 3);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Combadge");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, "Combadge", 2);
    }
}
