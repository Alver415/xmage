package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class DrLeonardBonesMcCoyTest extends CardTestPlayerBase {

    private static final String mccoy = "Dr. Leonard \"Bones\" McCoy";

    @Test
    public void test_Mode1_ReturnNonDoctorPermanentCard() {
        // * Return target non-Doctor permanent card from your graveyard to your hand.
        addCard(Zone.HAND, playerA, mccoy);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 3);
        addCard(Zone.GRAVEYARD, playerA, "Grizzly Bears");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, mccoy);
        setModeChoice(playerA, "1");
        addTarget(playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertHandCount(playerA, "Grizzly Bears", 1);
    }

    @Test
    public void test_Mode2_DiesReturnsAtEndStepWithCounter() {
        // * Choose up to one other target creature. When it dies this turn, return that card to the battlefield under
        // its owner's control with a +1/+1 counter on it at the beginning of the next end step.
        addCard(Zone.HAND, playerA, mccoy);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 3);
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");
        addCard(Zone.HAND, playerA, "Lightning Bolt");
        addCard(Zone.BATTLEFIELD, playerA, "Mountain");

        activateManaAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{T}: Add {G}", 3); // keep the Mountain for the Bolt
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, mccoy);
        setModeChoice(playerA, "2");
        addTarget(playerA, "Grizzly Bears");
        castSpell(1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Lightning Bolt", "Grizzly Bears");
        waitStackResolved(1, PhaseStep.POSTCOMBAT_MAIN);
        checkPermanentCount("died", 1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Grizzly Bears", 0);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertCounterCount(playerA, "Grizzly Bears", CounterType.P1P1, 1);
    }
}
