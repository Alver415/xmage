package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class NyotaUhuraCommunicationsTest extends CardTestPlayerBase {

    private static final String uhura = "Nyota Uhura, Communications";

    @Test
    public void test_OpponentCastsChosenManaValue_Draw() {
        // Hailing Frequencies -- As Nyota Uhura enters, choose a number between 0 and 10.
        // Open a Channel -- Whenever an opponent casts a spell with mana value equal to the chosen number, you draw a card.
        addCard(Zone.HAND, playerA, uhura);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 3);
        addCard(Zone.HAND, playerB, "Lightning Bolt");
        addCard(Zone.HAND, playerB, "Shock");
        addCard(Zone.BATTLEFIELD, playerB, "Mountain", 2);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, uhura);
        setChoiceAmount(playerA, 1);

        castSpell(2, PhaseStep.PRECOMBAT_MAIN, playerB, "Lightning Bolt", playerA);
        waitStackResolved(2, PhaseStep.PRECOMBAT_MAIN);
        castSpell(2, PhaseStep.PRECOMBAT_MAIN, playerB, "Shock", playerA);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.END_TURN);
        execute();

        assertLife(playerA, 20 - 3 - 2);
        assertHandCount(playerA, 2); // one per spell with mana value 1
    }
}
