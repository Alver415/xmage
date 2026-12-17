package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class TheGuardianOfForeverTest extends CardTestPlayerBase {

    private static final String guardian = "The Guardian of Forever";

    @Test
    public void test_SacrificeThenReturnAtNextEndStep() {
        // {4}, Sacrifice another nontoken creature: Return that card to the battlefield under its owner's control
        // at the beginning of the next end step.
        addCard(Zone.BATTLEFIELD, playerA, guardian);
        addCard(Zone.BATTLEFIELD, playerA, "Wastes", 4);
        addCard(Zone.BATTLEFIELD, playerA, "Hill Giant");
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{4}, Sacrifice");
        setChoice(playerA, "Hill Giant");

        checkGraveyardCount("sacrificed", 1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Hill Giant", 1);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertPermanentCount(playerA, "Hill Giant", 1);
        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertGraveyardCount(playerA, "Hill Giant", 0);
    }
}
