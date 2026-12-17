package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class TashaYarOutOfTimeTest extends CardTestPlayerBase {

    private static final String tasha = "Tasha Yar, Out of Time";

    @Test
    public void test_GraveyardAbility_TokenCopySacrificedAtEndStep() {
        // {2}{R}, Exile this card from your graveyard: Create a token that's a copy of this card.
        // Sacrifice it at the beginning of the next end step. Activate only as a sorcery.
        addCard(Zone.GRAVEYARD, playerA, tasha);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 3);

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{2}{R}, Exile");
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        checkPermanentCount("token", 1, PhaseStep.PRECOMBAT_MAIN, playerA, tasha, 1);
        attack(1, playerA, tasha); // haste

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertLife(playerB, 20 - 2);
        assertPermanentCount(playerA, tasha, 0);
        assertExileCount(playerA, tasha, 1);
    }

    @Test
    public void test_Dies_ExileTopMayPlay() {
        // When Tasha Yar dies, exile the top card of your library. Until the end of your next turn, you may play that card.
        skipInitShuffling();
        addCard(Zone.LIBRARY, playerA, "Shock");
        addCard(Zone.BATTLEFIELD, playerA, tasha);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 2);
        addCard(Zone.HAND, playerA, "Lightning Bolt");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", tasha);
        castSpell(1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Shock", playerB);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, tasha, 1);
        assertGraveyardCount(playerA, "Shock", 1);
        assertLife(playerB, 20 - 2);
    }
}
