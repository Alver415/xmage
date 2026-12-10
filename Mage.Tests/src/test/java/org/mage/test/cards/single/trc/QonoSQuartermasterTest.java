package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class QonoSQuartermasterTest extends CardTestPlayerBase {

    private static final String quartermaster = "Qo'noS Quartermaster";

    @Test
    public void test_Attack_AddManaThatPersistsUntilEndOfTurn() {
        // Whenever this creature attacks, add one mana of any color. Until end of turn, you don't lose this mana
        // as steps and phases end.
        addCard(Zone.BATTLEFIELD, playerA, quartermaster);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 1);
        addCard(Zone.HAND, playerA, "Grizzly Bears"); // {1}{G}

        attack(1, playerA, quartermaster);
        setChoice(playerA, "Green");

        castSpell(1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertLife(playerB, 20 - 2);
        assertPermanentCount(playerA, "Grizzly Bears", 1);
    }
}
