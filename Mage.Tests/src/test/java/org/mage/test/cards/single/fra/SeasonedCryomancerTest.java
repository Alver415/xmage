package org.mage.test.cards.single.fra;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class SeasonedCryomancerTest extends CardTestPlayerBase {

    private static final String cryomancer = "Seasoned Cryomancer";

    @Test
    public void test_Etb_DiscardTwoNonland_TapAndStunTwo() {
        // When this creature enters, draw two cards, then discard two cards. When you discard one or more nonland
        // cards this way, tap up to that many target creatures and put a stun counter on each of them.
        removeAllCardsFromLibrary(playerA);
        addCard(Zone.LIBRARY, playerA, "Lightning Bolt", 2);
        addCard(Zone.HAND, playerA, cryomancer);
        addCard(Zone.HAND, playerA, "Mountain");
        addCard(Zone.BATTLEFIELD, playerA, "Island", 3);
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, cryomancer);
        setChoice(playerA, "Lightning Bolt^Lightning Bolt"); // discard
        addTarget(playerA, "Grizzly Bears^Hill Giant"); // reflexive trigger

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, "Lightning Bolt", 2);
        assertHandCount(playerA, "Mountain", 1);
        assertTapped("Grizzly Bears", true);
        assertTapped("Hill Giant", true);
        assertCounterCount(playerB, "Grizzly Bears", CounterType.STUN, 1);
        assertCounterCount(playerB, "Hill Giant", CounterType.STUN, 1);
    }

    @Test
    public void test_Graveyard_ExileToDrawTwo() {
        // {3}{U}{U}, Exile this card from your graveyard: Draw two cards.
        addCard(Zone.GRAVEYARD, playerA, cryomancer);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 5);

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{3}{U}{U}, Exile");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertExileCount(playerA, cryomancer, 1);
        assertHandCount(playerA, 2);
    }
}
