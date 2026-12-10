package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class RightOfVengeanceTest extends CardTestPlayerBase {

    @Test
    public void test_CombatDamageToYou_DestroysCreatureAndCreatesKlingon() {
        // Until end of turn, whenever a creature deals combat damage to you, destroy that creature and
        // create a 2/1 red Klingon Warrior creature token with haste.
        addCard(Zone.HAND, playerA, "Right of Vengeance");
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 4);
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant");

        attack(2, playerB, "Grizzly Bears");
        castSpell(2, PhaseStep.DECLARE_ATTACKERS, playerA, "Right of Vengeance");

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.END_TURN);
        execute();

        assertLife(playerA, 20 - 2);
        assertGraveyardCount(playerB, "Grizzly Bears", 1);
        assertPermanentCount(playerB, "Hill Giant", 1);
        assertPermanentCount(playerA, "Klingon Warrior Token", 1);
    }
}
