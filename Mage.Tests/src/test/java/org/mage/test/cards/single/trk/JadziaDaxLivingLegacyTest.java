package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class JadziaDaxLivingLegacyTest extends CardTestPlayerBase {

    private static final String jadzia = "Jadzia Dax, Living Legacy";

    @Test
    public void test_FirstMain_CounterAndMana() {
        // At the beginning of your first main phase, put a +1/+1 counter on Jadzia Dax, then add an amount of {G}
        // equal to the number of counters on her.
        addCard(Zone.BATTLEFIELD, playerA, jadzia);
        addCard(Zone.BATTLEFIELD, playerA, "Forest");
        addCard(Zone.HAND, playerA, "Grizzly Bears"); // {1}{G}

        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN); // counter and mana trigger
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertCounterCount(playerA, jadzia, CounterType.P1P1, 1);
        assertPermanentCount(playerA, "Grizzly Bears", 1);
    }

    @Test
    public void test_TransferSymbiont() {
        // Transfer Symbiont -- {2}{G}, Discard this card: Put two +1/+1 counters on target creature.
        addCard(Zone.HAND, playerA, jadzia);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 3);
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "<i>Transfer Symbiont", "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, jadzia, 1);
        assertPowerToughness(playerA, "Grizzly Bears", 4, 4);
    }
}
