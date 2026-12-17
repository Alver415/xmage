package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class RegBarclayFidgetyFantasistTest extends CardTestPlayerBase {

    private static final String reg = "Reg Barclay, Fidgety Fantasist";

    @Test
    public void test_SeekOut_HasteTokenCopyExiledAtEndStep() {
        // Seek out -- Whenever you draw your second card each turn, create a token that's a copy of another target
        // creature you control, except it isn't legendary, it's an Illusion artifact in addition to its other types,
        // and it has haste. Exile that token at the beginning of the next end step.
        addCard(Zone.BATTLEFIELD, playerA, reg);
        addCard(Zone.BATTLEFIELD, playerA, "Hill Giant");
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);
        addCard(Zone.HAND, playerA, "Think Twice");

        castSpell(3, PhaseStep.PRECOMBAT_MAIN, playerA, "Think Twice");
        addTarget(playerA, "Hill Giant");
        waitStackResolved(3, PhaseStep.PRECOMBAT_MAIN);

        checkPermanentCount("token created", 3, PhaseStep.PRECOMBAT_MAIN, playerA, "Hill Giant", 2);
        checkPermanentCount("token kept until end step", 3, PhaseStep.POSTCOMBAT_MAIN, playerA, "Hill Giant", 2);

        setStrictChooseMode(true);
        setStopAt(4, PhaseStep.UPKEEP);
        execute();

        assertPermanentCount(playerA, "Hill Giant", 1);
    }
}
