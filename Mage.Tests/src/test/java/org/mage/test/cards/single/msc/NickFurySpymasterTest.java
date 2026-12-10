package org.mage.test.cards.single.msc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.abilities.keyword.IndestructibleAbility;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class NickFurySpymasterTest extends CardTestPlayerBase {

    private static final String fury = "Nick Fury, Spymaster";

    @Test
    public void test_AttackAlone_DrawAndPutCreatureAttacking() {
        // Whenever a creature you control attacks alone, draw a card. Then you may put a creature card with mana
        // value 3 or less from your hand onto the battlefield. It enters tapped and attacking and gains
        // indestructible until end of turn.
        skipInitShuffling();
        addCard(Zone.BATTLEFIELD, playerA, fury); // 4/4
        addCard(Zone.LIBRARY, playerA, "Island");
        addCard(Zone.HAND, playerA, "Grizzly Bears");
        addCard(Zone.HAND, playerA, "Elite Vanguard");
        addCard(Zone.HAND, playerA, "Serra Angel"); // mana value too high

        attack(1, playerA, fury, playerB);
        setChoice(playerA, true);
        setChoice(playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertHandCount(playerA, "Island", 1);
        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertTapped("Grizzly Bears", true);
        assertAbility(playerA, "Grizzly Bears", IndestructibleAbility.getInstance(), true);
        assertLife(playerB, 20 - 4 - 2);
    }
}
