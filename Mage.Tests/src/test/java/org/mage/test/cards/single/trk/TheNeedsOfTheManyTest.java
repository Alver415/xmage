package org.mage.test.cards.single.trk;

import mage.abilities.keyword.HexproofAbility;
import mage.abilities.keyword.IndestructibleAbility;
import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class TheNeedsOfTheManyTest extends CardTestPlayerBase {

    private static final String needs = "The Needs of the Many";

    @Test
    public void test_ProtectionAndDamagePrevention() {
        // As an additional cost to cast this spell, sacrifice a creature.
        // Creatures you control gain hexproof and indestructible until end of turn. You gain hexproof until end of turn.
        // Prevent all damage that would be dealt to you this turn. Exile The Needs of the Many.
        addCard(Zone.HAND, playerA, needs);
        addCard(Zone.HAND, playerA, "Flame Rift"); // {1}{R}: deals 4 damage to each player
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerA, "Silvercoat Lion");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, needs);
        setChoice(playerA, "Grizzly Bears"); // sacrifice
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Flame Rift");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertGraveyardCount(playerA, "Grizzly Bears", 1);
        assertExileCount(playerA, needs, 1);
        assertAbility(playerA, "Silvercoat Lion", HexproofAbility.getInstance(), true);
        assertAbility(playerA, "Silvercoat Lion", IndestructibleAbility.getInstance(), true);
        assertLife(playerA, 20);
        assertLife(playerB, 20 - 4);
    }
}
