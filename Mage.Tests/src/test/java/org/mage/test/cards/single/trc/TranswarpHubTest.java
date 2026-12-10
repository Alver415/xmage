package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class TranswarpHubTest extends CardTestPlayerBase {

    private static final String hub = "Transwarp Hub";

    @Test
    public void test_Enters_MillFive_ReturnUpToTwoArtifacts() {
        // When this Spacecraft enters, mill five cards. You may put up to two artifact cards from among them into your hand.
        addCard(Zone.HAND, playerA, hub);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 3);
        addCard(Zone.LIBRARY, playerA, "Mind Stone");
        addCard(Zone.LIBRARY, playerA, "Ornithopter");
        addCard(Zone.LIBRARY, playerA, "Sol Ring");
        addCard(Zone.LIBRARY, playerA, "Grizzly Bears");
        addCard(Zone.LIBRARY, playerA, "Forest");
        skipInitShuffling();

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, hub);
        setChoice(playerA, "Sol Ring^Mind Stone");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertHandCount(playerA, "Sol Ring", 1);
        assertHandCount(playerA, "Mind Stone", 1);
        assertGraveyardCount(playerA, "Ornithopter", 1);
        assertGraveyardCount(playerA, "Grizzly Bears", 1);
        assertGraveyardCount(playerA, "Forest", 1);
    }

    @Test
    public void test_Station3_MakesCreatureUnblockable() {
        // STATION 3+ {T}: Target creature can't be blocked this turn.
        addCard(Zone.BATTLEFIELD, playerA, hub);
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant");

        addCounters(1, PhaseStep.UPKEEP, playerA, hub, CounterType.CHARGE, 2);
        checkPlayableAbility("station 2", 1, PhaseStep.UPKEEP, playerA, "{T}: Target creature", false);
        addCounters(1, PhaseStep.PRECOMBAT_MAIN, playerA, hub, CounterType.CHARGE, 1);
        checkPlayableAbility("station 3", 1, PhaseStep.PRECOMBAT_MAIN, playerA, "{T}: Target creature", true);
        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{T}: Target creature", "Grizzly Bears");
        attack(1, playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_COMBAT);
        execute();

        assertLife(playerB, 20 - 2);
        assertPermanentCount(playerA, "Grizzly Bears", 1);
    }
}
