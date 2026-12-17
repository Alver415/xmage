package org.mage.test.cards.single.msc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class CosmicCrucibleTest extends CardTestPlayerBase {

    private static final String crucible = "Cosmic Crucible";

    @Test
    public void test_ManaAndCopyOnlyOncePerTurn() {
        // At the beginning of your first main phase, add four mana in any combination of colors.
        // Whenever you cast a noncreature spell, you may copy it. You may choose new targets for the copy.
        // Do this only once each turn.
        addCard(Zone.BATTLEFIELD, playerA, crucible);
        addCard(Zone.HAND, playerA, "Lightning Bolt", 2);

        setChoiceAmount(playerA, 0, 0, 0, 4, 0); // {R}{R}{R}{R}
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN); // mana trigger

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        setChoice(playerA, true); // copy it
        setChoice(playerA, false); // keep targets
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB); // no second copy

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();

        assertLife(playerB, 20 - 3 * 3);
    }
}
