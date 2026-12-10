package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class SuluSpaceSwashbucklerTest extends CardTestPlayerBase {

    private static final String sulu = "Sulu, Space Swashbuckler";

    @Test
    public void test_EquipmentEntered_DrawOnTap() {
        // Whenever Sulu becomes tapped, if an Equipment or Spacecraft entered the battlefield under your control this turn, draw a card.
        addCard(Zone.BATTLEFIELD, playerA, sulu);
        addCard(Zone.BATTLEFIELD, playerA, "Plains");
        addCard(Zone.HAND, playerA, "Bonesplitter");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Bonesplitter");
        attack(1, playerA, sulu);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_COMBAT);
        execute();

        assertLife(playerB, 20 - 2);
        assertHandCount(playerA, 1);
    }

    @Test
    public void test_NothingEntered_NoDraw() {
        addCard(Zone.BATTLEFIELD, playerA, sulu);

        attack(1, playerA, sulu);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_COMBAT);
        execute();

        assertLife(playerB, 20 - 2);
        assertHandCount(playerA, 0);
    }
}
