package org.mage.test.cards.single.trc;

import mage.abilities.keyword.MenaceAbility;
import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class ExtractionIntegrantTest extends CardTestPlayerBase {

    private static final String integrant = "Extraction Integrant";

    @Test
    public void test_ArtifactCreatureBlocked_BlockersGetMinusOne() {
        // Artifact creatures you control have menace and "Whenever a creature blocks this creature, that creature
        // gets -1/-1 until end of turn."
        addCard(Zone.BATTLEFIELD, playerA, integrant);
        addCard(Zone.BATTLEFIELD, playerA, "Ornithopter"); // 0/2 artifact creature, flying
        addCard(Zone.BATTLEFIELD, playerB, "Llanowar Elves"); // 1/1
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");

        checkAbility("menace", 1, PhaseStep.PRECOMBAT_MAIN, playerA, integrant, MenaceAbility.class, true);
        checkAbility("menace", 1, PhaseStep.PRECOMBAT_MAIN, playerA, "Ornithopter", MenaceAbility.class, true);

        attack(1, playerA, integrant);
        block(1, playerB, "Llanowar Elves", integrant);
        block(1, playerB, "Grizzly Bears", integrant);
        setChoice(playerA, "Whenever a creature blocks this creature"); // order of two identical triggers

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_COMBAT);
        execute();

        // both blockers got -1/-1: Elves died to the trigger, Bears (now 1/1) traded with the 1/1 Integrant
        assertGraveyardCount(playerB, "Llanowar Elves", 1);
        assertGraveyardCount(playerA, integrant, 1);
        assertGraveyardCount(playerB, "Grizzly Bears", 1);
    }
}
