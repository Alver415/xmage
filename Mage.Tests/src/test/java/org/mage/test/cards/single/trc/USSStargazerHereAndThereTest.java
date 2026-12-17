package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class USSStargazerHereAndThereTest extends CardTestPlayerBase {

    @Test
    public void test_PicardManeuver() {
        // STATION 6+ | Flying
        // Picard Maneuver -- Whenever U.S.S. Stargazer attacks, create a tapped and attacking 4/3 colorless
        // Spacecraft Illusion artifact creature token with flying. Exile that token at end of combat.
        // 4/3
        addCard(Zone.BATTLEFIELD, playerA, "U.S.S. Stargazer, Here and There");
        addCounters(1, PhaseStep.UPKEEP, playerA, "U.S.S. Stargazer, Here and There", CounterType.CHARGE, 6);

        attack(1, playerA, "U.S.S. Stargazer, Here and There", playerB);
        checkPermanentCount("token attacking", 1, PhaseStep.DECLARE_BLOCKERS, playerA, "Spacecraft Illusion Token", 1);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertLife(playerB, 20 - 4 - 4);
        assertPermanentCount(playerA, "Spacecraft Illusion Token", 0);
    }
}
