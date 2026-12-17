package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class AlexanderShipsFoolTest extends CardTestPlayerBase {

    private static final String alexander = "Alexander, Ship's Fool";

    @Test
    public void test_RevealDraw_DamageEqualsGreatestManaValue() {
        // {T}: Each player reveals the top card of their library, then draws a card. Alexander deals X damage to a
        // random opponent, where X is the greatest mana value among cards revealed this way.
        addCard(Zone.BATTLEFIELD, playerA, alexander);
        addCard(Zone.LIBRARY, playerA, "Hill Giant"); // mv 4
        addCard(Zone.LIBRARY, playerB, "Lightning Bolt"); // mv 1
        skipInitShuffling();

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{T}: Each player");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertLife(playerB, 20 - 4);
        assertHandCount(playerA, "Hill Giant", 1);
        assertHandCount(playerB, "Lightning Bolt", 1);
    }
}
