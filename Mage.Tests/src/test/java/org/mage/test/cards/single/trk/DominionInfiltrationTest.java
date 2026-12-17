package org.mage.test.cards.single.trk;

import mage.abilities.keyword.ChangelingAbility;
import mage.abilities.keyword.HasteAbility;
import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class DominionInfiltrationTest extends CardTestPlayerBase {

    private static final String infiltration = "Dominion Infiltration";

    @Test
    public void test_TokenCopiesWithChangelingAndHaste_ExiledAtEndStep() {
        // Choose X target creatures your opponents control. For each of them, create a token that's a copy of that
        // creature, except it has changeling. Those tokens gain haste. Exile those tokens at the beginning of the next end step.
        addCard(Zone.HAND, playerA, infiltration);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 5);
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerB, "Silvercoat Lion");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, infiltration);
        setChoice(playerA, "X=2");
        addTarget(playerA, "Grizzly Bears^Silvercoat Lion");

        attack(1, playerA, "Grizzly Bears");
        attack(1, playerA, "Silvercoat Lion");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_COMBAT);
        execute();

        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertPermanentCount(playerA, "Silvercoat Lion", 1);
        assertAbility(playerA, "Grizzly Bears", new ChangelingAbility(), true);
        assertAbility(playerA, "Grizzly Bears", HasteAbility.getInstance(), true);
        assertLife(playerB, 20 - 2 - 2);
    }

    @Test
    public void test_TokensExiledAtEndStep() {
        addCard(Zone.HAND, playerA, infiltration);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 4);
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, infiltration);
        setChoice(playerA, "X=1");
        addTarget(playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertPermanentCount(playerA, "Grizzly Bears", 0);
        assertPermanentCount(playerB, "Grizzly Bears", 1);
    }
}
