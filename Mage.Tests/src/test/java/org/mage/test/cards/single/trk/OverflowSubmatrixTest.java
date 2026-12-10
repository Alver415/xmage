package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class OverflowSubmatrixTest extends CardTestPlayerBase {

    @Test
    public void test_CastArtifactCreatureFromGraveyard_EntersWithFinality() {
        // Once during each of your turns, you may cast an artifact creature spell from your graveyard.
        // If you cast a spell this way, that artifact creature enters with a finality counter on it.
        addCard(Zone.BATTLEFIELD, playerA, "Overflow Submatrix");
        addCard(Zone.BATTLEFIELD, playerA, "Swamp", 2);
        addCard(Zone.GRAVEYARD, playerA, "Bronze Sable");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Bronze Sable");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, "Bronze Sable", 1);
        assertCounterCount(playerA, "Bronze Sable", CounterType.FINALITY, 1);
    }
}
