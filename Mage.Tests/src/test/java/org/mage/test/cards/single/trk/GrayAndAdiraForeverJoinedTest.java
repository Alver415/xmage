package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class GrayAndAdiraForeverJoinedTest extends CardTestPlayerBase {

    private static final String grayAdira = "Gray and Adira, Forever Joined";

    @Test
    public void test_NoncreatureSpellCast_CopyTargetCreature() {
        // At the beginning of combat on your turn, if you've cast a noncreature spell this turn, create a token that's
        // a copy of target creature you control, except it isn't legendary. It gains haste until end of turn.
        // Sacrifice it at the beginning of the next end step.
        addCard(Zone.BATTLEFIELD, playerA, grayAdira);
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerA, "Mountain");
        addCard(Zone.HAND, playerA, "Lightning Bolt");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        addTarget(playerA, "Grizzly Bears");
        checkPermanentCount("copy", 1, PhaseStep.DECLARE_ATTACKERS, playerA, "Grizzly Bears", 2);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertPermanentCount(playerA, "Grizzly Bears", 1);
    }

    @Test
    public void test_NoNoncreatureSpell_NoTrigger() {
        addCard(Zone.BATTLEFIELD, playerA, grayAdira);
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertPermanentCount(playerA, "Grizzly Bears", 1);
    }
}
