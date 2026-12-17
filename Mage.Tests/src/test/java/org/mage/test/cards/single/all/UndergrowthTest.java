package org.mage.test.cards.single.all;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class UndergrowthTest extends CardTestPlayerBase {

    private static final String undergrowth = "Undergrowth";

    @Test
    public void test_NotPaid_PreventsAllCombatDamage() {
        // Prevent all combat damage that would be dealt this turn.
        addCard(Zone.HAND, playerA, undergrowth);
        addCard(Zone.BATTLEFIELD, playerA, "Forest");
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 3);
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerB, "Raging Goblin"); // red 1/1 haste

        attack(2, playerB, "Grizzly Bears", playerA);
        attack(2, playerB, "Raging Goblin", playerA);
        castSpell(2, PhaseStep.DECLARE_ATTACKERS, playerA, undergrowth);
        setChoice(playerA, false); // don't pay {2}{R}

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.END_TURN);
        execute();

        assertLife(playerA, 20);
    }

    @Test
    public void test_Paid_RedCreaturesStillDealDamage() {
        // As an additional cost to cast Undergrowth, you may pay {2}{R}. If its additional cost was paid,
        // Undergrowth doesn't affect combat damage that would be dealt by red creatures.
        addCard(Zone.HAND, playerA, undergrowth);
        addCard(Zone.BATTLEFIELD, playerA, "Forest");
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 3);
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerB, "Raging Goblin"); // red 1/1 haste

        attack(2, playerB, "Grizzly Bears", playerA);
        attack(2, playerB, "Raging Goblin", playerA);
        castSpell(2, PhaseStep.DECLARE_ATTACKERS, playerA, undergrowth);
        setChoice(playerA, true); // pay {2}{R}

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.END_TURN);
        execute();

        assertTappedCount("Mountain", true, 3);
        assertLife(playerA, 20 - 1);
    }
}
