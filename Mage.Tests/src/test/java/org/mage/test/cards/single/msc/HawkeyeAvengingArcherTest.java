package org.mage.test.cards.single.msc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class HawkeyeAvengingArcherTest extends CardTestPlayerBase {

    private static final String hawkeye = "Hawkeye, Avenging Archer";

    @Test
    public void test_PingKillsOpponentCreature_DrawCard() {
        // Whenever a creature an opponent controls dies, if Hawkeye dealt damage to it this turn, draw a card.
        // {T}: Hawkeye deals 1 damage to any target.
        addCard(Zone.BATTLEFIELD, playerA, hawkeye);
        addCard(Zone.BATTLEFIELD, playerB, "Llanowar Elves");

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{T}: {this} deals 1 damage", "Llanowar Elves");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerB, "Llanowar Elves", 1);
        assertHandCount(playerA, 1);
    }

    @Test
    public void test_OwnCreatureDies_NoDraw() {
        addCard(Zone.BATTLEFIELD, playerA, hawkeye);
        addCard(Zone.BATTLEFIELD, playerA, "Llanowar Elves");

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{T}: {this} deals 1 damage", "Llanowar Elves");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, "Llanowar Elves", 1);
        assertHandCount(playerA, 0);
    }
}
