package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class LtArexEverAdaptingTest extends CardTestPlayerBase {

    private static final String arex = "Lt. Arex, Ever-Adapting";

    @Test
    public void test_EntersDrawPutLands_PowerFromDifferentlyNamedLands() {
        // Strange new worlds -- Lt. Arex's power and toughness are each equal to the number of differently named
        // lands you control.
        // When Lt. Arex enters, draw three cards. You may put up to three land cards from your hand onto the
        // battlefield tapped.
        addCard(Zone.HAND, playerA, arex);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 5);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);
        addCard(Zone.HAND, playerA, "Plains");
        addCard(Zone.HAND, playerA, "Swamp");
        addCard(Zone.LIBRARY, playerA, "Lightning Bolt");
        addCard(Zone.LIBRARY, playerA, "Wastes");
        addCard(Zone.LIBRARY, playerA, "Mountain");
        skipInitShuffling();

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, arex);
        setChoice(playerA, "Plains^Swamp^Mountain");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertTapped("Plains", true);
        assertTapped("Mountain", true);
        assertHandCount(playerA, "Wastes", 1);
        assertHandCount(playerA, "Lightning Bolt", 1);
        // Forest, Island, Plains, Swamp, Mountain
        assertPowerToughness(playerA, arex, 5, 5);
    }
}
