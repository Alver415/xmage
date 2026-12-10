package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class ShoreLeavePlanetTest extends CardTestPlayerBase {

    private static final String planet = "Shore Leave Planet";

    @Test
    public void test_BecomesCopyUntilEndOfTurn() {
        // {4}{U}: This land becomes a copy of target creature you control until end of turn, except it isn't
        // legendary and it's a Robot artifact in addition to its other types.
        addCard(Zone.BATTLEFIELD, playerA, planet);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 5);
        addCard(Zone.BATTLEFIELD, playerA, "Hill Giant");
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{4}{U}:", "Hill Giant");

        checkPermanentCount("copy", 1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Hill Giant", 2);
        checkPermanentCount("copy", 1, PhaseStep.POSTCOMBAT_MAIN, playerA, planet, 0);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertPermanentCount(playerA, planet, 1);
        assertPermanentCount(playerA, "Hill Giant", 1);
    }
}
