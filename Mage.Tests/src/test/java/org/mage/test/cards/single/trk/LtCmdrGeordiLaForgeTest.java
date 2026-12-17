package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class LtCmdrGeordiLaForgeTest extends CardTestPlayerBase {

    @Test
    public void test_ChargeCountersDoubled() {
        // If you would put one or more charge counters on an artifact you control, put twice that many charge counters on that artifact instead.
        addCard(Zone.BATTLEFIELD, playerA, "Lt. Cmdr. Geordi La Forge");
        addCard(Zone.BATTLEFIELD, playerA, "Gemstone Array"); // {2}: Put a charge counter on this artifact.
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{2}: Put a charge counter");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertCounterCount(playerA, "Gemstone Array", CounterType.CHARGE, 2);
    }
}
