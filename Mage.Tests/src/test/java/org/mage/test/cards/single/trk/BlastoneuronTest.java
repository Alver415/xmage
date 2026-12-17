package org.mage.test.cards.single.trk;

import mage.abilities.keyword.HasteAbility;
import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class BlastoneuronTest extends CardTestPlayerBase {

    private static final String blastoneuron = "Blastoneuron";

    @Test
    public void test_EtbTokenCopyWithHaste_AndDrain() {
        // When this creature enters, exile target creature card with mana value 3 or less from your graveyard.
        // Create a token that's a copy of it. That token gains haste. Sacrifice it at the beginning of the next end step.
        // Whenever one or more cards leave your graveyard, each opponent loses 1 life and you gain 1 life.
        addCard(Zone.HAND, playerA, blastoneuron);
        addCard(Zone.BATTLEFIELD, playerA, "Swamp", 4);
        addCard(Zone.GRAVEYARD, playerA, "Grizzly Bears");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, blastoneuron);
        addTarget(playerA, "Grizzly Bears");

        attack(1, playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_COMBAT);
        execute();

        assertExileCount(playerA, "Grizzly Bears", 1);
        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertAbility(playerA, "Grizzly Bears", HasteAbility.getInstance(), true);
        assertLife(playerB, 20 - 1 - 2);
        assertLife(playerA, 20 + 1);
    }

    @Test
    public void test_TokenSacrificedAtEndStep() {
        addCard(Zone.HAND, playerA, blastoneuron);
        addCard(Zone.BATTLEFIELD, playerA, "Swamp", 4);
        addCard(Zone.GRAVEYARD, playerA, "Grizzly Bears");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, blastoneuron);
        addTarget(playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertPermanentCount(playerA, "Grizzly Bears", 0);
        assertPermanentCount(playerA, blastoneuron, 1);
    }
}
