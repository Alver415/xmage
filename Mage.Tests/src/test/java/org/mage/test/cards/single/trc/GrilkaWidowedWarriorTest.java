package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class GrilkaWidowedWarriorTest extends CardTestPlayerBase {

    private static final String grilka = "Grilka, Widowed Warrior";

    @Test
    public void test_StealAttack_CreatesTappedTreasures() {
        // When Grilka enters, gain control of target creature an opponent controls until end of turn. Untap it.
        // Until end of turn, it gains trample, haste, and "Whenever this creature deals combat damage to a player,
        // create that many tapped Treasure tokens."
        addCard(Zone.HAND, playerA, grilka);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 6);
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant", 1, true); // tapped
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, grilka);
        addTarget(playerA, "Hill Giant");

        attack(1, playerA, "Hill Giant");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_COMBAT);
        execute();

        assertLife(playerB, 20 - 3);
        assertPermanentCount(playerA, "Treasure Token", 3);
        assertTappedCount("Treasure Token", true, 3);
    }
}
