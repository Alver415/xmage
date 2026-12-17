package org.mage.test.cards.single.trc;

import mage.abilities.keyword.HasteAbility;
import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class USSFarragutBoldExplorerTest extends CardTestPlayerBase {

    private static final String farragut = "U.S.S. Farragut, Bold Explorer";

    @Test
    public void test_Landfall_PutCreatureWithHaste_BottomAtEndStepAndDraw() {
        // Landfall -- Whenever a land you control enters, you may put a creature card from your hand onto the
        // battlefield. That creature gains haste. At the beginning of the next end step, put it on the bottom of
        // your library. When you do, draw a card.
        addCard(Zone.BATTLEFIELD, playerA, farragut);
        addCard(Zone.HAND, playerA, "Forest");
        addCard(Zone.HAND, playerA, "Hill Giant");
        addCard(Zone.HAND, playerA, "Grizzly Bears");

        playLand(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Forest");
        setChoice(playerA, "Hill Giant");
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN); // landfall trigger

        checkAbility("haste", 1, PhaseStep.PRECOMBAT_MAIN, playerA, "Hill Giant", HasteAbility.class, true);
        attack(1, playerA, "Hill Giant");

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertLife(playerB, 20 - 3);
        assertPermanentCount(playerA, "Hill Giant", 0);
        assertLibraryCount(playerA, "Hill Giant", 1);
        assertHandCount(playerA, "Grizzly Bears", 1);
        assertHandCount(playerA, 2); // Grizzly Bears + drawn card
    }
}
