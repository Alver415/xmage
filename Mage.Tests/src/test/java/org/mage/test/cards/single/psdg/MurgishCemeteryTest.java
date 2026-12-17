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
public class MurgishCemeteryTest extends CardTestPlayerBase {

    @Test
    public void test_CreatesZombieTwoToSix() {
        // {3}{B}, Discard a card: Create an X/X black Zombie creature token, where X is a number from 2 to 6
        // chosen at random.
        addCard(Zone.BATTLEFIELD, playerA, "Murgish Cemetery");
        addCard(Zone.BATTLEFIELD, playerA, "Swamp", 4);
        addCard(Zone.HAND, playerA, "Lightning Bolt");

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{3}{B}, Discard a card");
        setChoice(playerA, "Lightning Bolt"); // discard cost

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertGraveyardCount(playerA, "Lightning Bolt", 1);
        assertPermanentCount(playerA, "Zombie Token", 1);
        Permanent zombie = getPermanent("Zombie Token");
        int power = zombie.getPower().getValue();
        Assert.assertTrue("power must be 2..6, but was " + power, power >= 2 && power <= 6);
        Assert.assertEquals(power, zombie.getToughness().getValue());
    }
}
