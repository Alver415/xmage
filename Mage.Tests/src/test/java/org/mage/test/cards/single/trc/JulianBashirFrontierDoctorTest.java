package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class JulianBashirFrontierDoctorTest extends CardTestPlayerBase {

    private static final String bashir = "Julian Bashir, Frontier Doctor";

    @Test
    public void test_SeekOutThenAttack_ReturnsCreatureWithManaValueUpToPower() {
        // Seek out -- Whenever you draw your second card each turn, put a +1/+1 counter on Julian Bashir.
        // Whenever Julian Bashir attacks, return target creature card with mana value X or less from your
        // graveyard to the battlefield, where X is Julian Bashir's power.
        addCard(Zone.BATTLEFIELD, playerA, bashir);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);
        addCard(Zone.HAND, playerA, "Think Twice"); // draw a card (second card this turn)
        addCard(Zone.GRAVEYARD, playerA, "Grizzly Bears"); // mv 2
        addCard(Zone.GRAVEYARD, playerA, "Hill Giant"); // mv 4
        addCard(Zone.GRAVEYARD, playerA, "Llanowar Elves"); // mv 1

        castSpell(3, PhaseStep.PRECOMBAT_MAIN, playerA, "Think Twice");

        attack(3, playerA, bashir);
        addTarget(playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_COMBAT);
        execute();

        assertCounterCount(playerA, bashir, CounterType.P1P1, 1);
        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertGraveyardCount(playerA, "Hill Giant", 1);
        assertGraveyardCount(playerA, "Llanowar Elves", 1);
    }
}
