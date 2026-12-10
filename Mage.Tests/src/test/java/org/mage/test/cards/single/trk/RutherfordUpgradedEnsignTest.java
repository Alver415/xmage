package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class RutherfordUpgradedEnsignTest extends CardTestPlayerBase {

    private static final String rutherford = "Rutherford, Upgraded Ensign";

    @Test
    public void test_CastSpacecraft_PutsCounter() {
        // Whenever you cast a Spacecraft spell, put a +1/+1 counter on target creature.
        addCard(Zone.BATTLEFIELD, playerA, rutherford);
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 3);
        addCard(Zone.HAND, playerA, "Class-F Shuttlecraft");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Class-F Shuttlecraft");
        addTarget(playerA, rutherford);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, "Class-F Shuttlecraft", 1);
        assertCounterCount(playerA, rutherford, CounterType.P1P1, 1);
    }
}
