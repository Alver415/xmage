package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class ChiefMontgomeryScottTest extends CardTestPlayerBase {

    private static final String scotty = "Chief Montgomery Scott";

    @Test
    public void test_PutCreatureWithCounters() {
        // Strange new worlds -- {6}, {T}: You may put a creature or Spacecraft card from your hand onto the
        // battlefield. It enters with X additional +1/+1 counters on it if it's a creature and X additional charge
        // counters on it if it's a Spacecraft, where X is the number of differently named lands you control.
        addCard(Zone.BATTLEFIELD, playerA, scotty);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 3);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 1); // 3 differently named lands
        addCard(Zone.HAND, playerA, "Hill Giant");
        addCard(Zone.HAND, playerA, "U.S.S. Defiant, Mirror Migrant");

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "<i>Strange new worlds");
        setChoice(playerA, "Hill Giant");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertCounterCount(playerA, "Hill Giant", CounterType.P1P1, 3);
        assertPowerToughness(playerA, "Hill Giant", 6, 6);
    }

    @Test
    public void test_PutSpacecraftWithChargeCounters() {
        addCard(Zone.BATTLEFIELD, playerA, scotty);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 3);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 1); // 3 differently named lands
        addCard(Zone.HAND, playerA, "Hill Giant");
        addCard(Zone.HAND, playerA, "Transwarp Hub");
        addCard(Zone.LIBRARY, playerA, "Wastes", 5); // milled by the Hub

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "<i>Strange new worlds");
        setChoice(playerA, "Transwarp Hub");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertCounterCount(playerA, "Transwarp Hub", CounterType.CHARGE, 3);
    }
}
