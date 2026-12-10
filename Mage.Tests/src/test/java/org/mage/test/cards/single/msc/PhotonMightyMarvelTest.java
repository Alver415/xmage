package org.mage.test.cards.single.msc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class PhotonMightyMarvelTest extends CardTestPlayerBase {

    private static final String photon = "Photon, Mighty Marvel";

    @Test
    public void test_CombatDamage_AddsManaThatPersists() {
        // Whenever Photon deals combat damage to a player, add that much mana of any one color. Until end of turn,
        // you don't lose this mana as steps and phases end.
        addCard(Zone.BATTLEFIELD, playerA, photon); // 2/4
        addCard(Zone.HAND, playerA, "Lightning Bolt");

        attack(1, playerA, photon, playerB);
        setChoice(playerA, "Red");
        castSpell(1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Lightning Bolt", playerB);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertLife(playerB, 20 - 2 - 3);
        assertGraveyardCount(playerA, "Lightning Bolt", 1);
    }
}
