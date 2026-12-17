package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class TheInnerLightTest extends CardTestPlayerBase {

    private static final String saga = "The Inner Light";

    @Test
    public void test_ReanimateThenDrawOnCombatDamage() {
        // I -- Return target green or white creature card from your graveyard to the battlefield.
        // II -- Choose target creature. Whenever it deals combat damage to a player this turn, you draw that many cards.
        addCard(Zone.HAND, playerA, saga);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 3);
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 2);
        addCard(Zone.GRAVEYARD, playerA, "Grizzly Bears");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, saga);
        addTarget(playerA, "Grizzly Bears"); // chapter I

        addTarget(playerA, "Grizzly Bears"); // chapter II
        attack(3, playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_COMBAT);
        execute();

        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertLife(playerB, 20 - 2);
        assertHandCount(playerA, 1 + 2); // draw step + 2 from the trigger
    }
}
