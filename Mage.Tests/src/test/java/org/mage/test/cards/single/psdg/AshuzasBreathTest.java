package org.mage.test.cards.single.psdg;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.game.permanent.Permanent;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class AshuzasBreathTest extends CardTestPlayerBase {

    @Test
    public void test_DealsZeroToTwoDamageToEachCreature() {
        // For each creature, choose a number from 0 to 2 at random. Ashuza's Breath deals that much damage to that creature.
        addCard(Zone.HAND, playerA, "Ashuza's Breath");
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Hill Giant"); // 3/3
        addCard(Zone.BATTLEFIELD, playerB, "Craw Wurm"); // 6/4

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Ashuza's Breath");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertGraveyardCount(playerA, "Ashuza's Breath", 1);
        for (String name : new String[]{"Hill Giant", "Craw Wurm"}) {
            Permanent permanent = getPermanent(name);
            Assert.assertNotNull(name + " must survive", permanent);
            Assert.assertTrue(name + " damage must be 0..2", permanent.getDamage() >= 0 && permanent.getDamage() <= 2);
        }
    }
}
