package org.mage.test.cards.single.msc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class HelmutZemoMastermindTest extends CardTestPlayerBase {

    private static final String zemo = "Helmut Zemo, Mastermind";

    @Test
    public void test_Attack_CastFromGraveyard_ExileAndCounter() {
        // Whenever Helmut Zemo attacks, you may cast target instant or sorcery card with mana value less than or
        // equal to his power from your graveyard. If that spell would be put into your graveyard, exile it instead.
        // If you cast a spell this way, put a +1/+1 counter on Helmut Zemo.
        addCard(Zone.BATTLEFIELD, playerA, zemo); // 2/2
        addCard(Zone.GRAVEYARD, playerA, "Lightning Bolt");
        addCard(Zone.BATTLEFIELD, playerA, "Mountain");

        attack(1, playerA, zemo, playerB);
        addTarget(playerA, "Lightning Bolt");
        setChoice(playerA, true); // cast it
        addTarget(playerA, playerB);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertExileCount(playerA, "Lightning Bolt", 1);
        assertCounterCount(playerA, zemo, CounterType.P1P1, 1);
        assertLife(playerB, 20 - 3 - 3);
    }
}
