package org.mage.test.cards.single.msc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class MoltenLavamancerTest extends CardTestPlayerBase {

    private static final String lavamancer = "Molten Lavamancer";

    @Test
    public void test_NoncombatDamage_OnlyOnceEachTurn() {
        // Whenever a source you control deals noncombat damage to one or more of your opponents during your turn,
        // you create a 1/1 red Elemental creature token. This ability triggers only once each turn.
        addCard(Zone.BATTLEFIELD, playerA, lavamancer);
        addCard(Zone.HAND, playerA, "Shock", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 2);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Shock", playerB);
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Shock", playerB);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertLife(playerB, 20 - 2 - 2);
        assertPermanentCount(playerA, "Elemental Token", 1);
    }

    @Test
    public void test_OpponentsTurn_NoToken() {
        addCard(Zone.BATTLEFIELD, playerA, lavamancer);
        addCard(Zone.HAND, playerA, "Shock");
        addCard(Zone.BATTLEFIELD, playerA, "Mountain");

        castSpell(2, PhaseStep.PRECOMBAT_MAIN, playerA, "Shock", playerB);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.END_TURN);
        execute();

        assertLife(playerB, 20 - 2);
        assertPermanentCount(playerA, "Elemental Token", 0);
    }
}
