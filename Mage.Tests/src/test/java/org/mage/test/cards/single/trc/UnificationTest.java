package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.counters.CounterType;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class UnificationTest extends CardTestPlayerBase {

    private static final String unification = "Unification";

    @Test
    public void test_ChaptersOneAndTwo() {
        // I -- The owner of up to one target creature draws two cards, then shuffles that creature into their library.
        // II -- You may put a Spacecraft card from your hand or graveyard onto the battlefield.
        addCard(Zone.HAND, playerA, unification);
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 3);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant");
        addCard(Zone.GRAVEYARD, playerA, "Atmospheric Greenhouse"); // ETB: +1/+1 counter on each creature you control
        addCard(Zone.HAND, playerA, "Borg Scout Sphere");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, unification);
        addTarget(playerA, "Hill Giant");

        checkPermanentCount("giant shuffled", 1, PhaseStep.POSTCOMBAT_MAIN, playerB, "Hill Giant", 0);
        checkHandCount("owner drew two", 1, PhaseStep.POSTCOMBAT_MAIN, playerB, 2);

        // chapter II on turn 3
        setChoice(playerA, "Atmospheric Greenhouse");

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_TURN);
        execute();

        assertLibraryCount(playerB, "Hill Giant", 1);
        assertPermanentCount(playerA, "Atmospheric Greenhouse", 1);
        assertCounterCount(playerA, "Grizzly Bears", CounterType.P1P1, 1);
        assertHandCount(playerA, "Borg Scout Sphere", 1);
    }
}
