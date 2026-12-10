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
public class HapatosMightTest extends CardTestPlayerBase {

    @Test
    public void test_BoostsPowerByZeroToSix() {
        // Target creature gets +X/+0 until end of turn, where X is a number from 0 to 6 chosen at random.
        addCard(Zone.HAND, playerA, "Hapato's Might");
        addCard(Zone.BATTLEFIELD, playerA, "Swamp", 3);
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Hapato's Might", "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        Permanent bears = getPermanent("Grizzly Bears");
        int power = bears.getPower().getValue();
        Assert.assertTrue("power must be 2..8, but was " + power, power >= 2 && power <= 8);
        Assert.assertEquals(2, bears.getToughness().getValue());
    }
}
