package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class TheWrathOfKhanTest extends CardTestPlayerBase {

    private static final String saga = "The Wrath of Khan";
    private static final String dreadmaw = "Colossal Dreadmaw"; // 6/6 trample

    @Test
    public void test_ChapterI_DamageThenStealAtCombat() {
        // I -- This Saga deals 4 damage to target creature an opponent controls. At the beginning of the next
        // combat this turn, gain control of that creature until end of turn. Untap it. It gains haste until end of turn.
        addCard(Zone.HAND, playerA, saga);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 3);
        addCard(Zone.BATTLEFIELD, playerB, dreadmaw, 1, true);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, saga);
        addTarget(playerA, dreadmaw);

        attack(1, playerA, dreadmaw);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_COMBAT);
        execute();

        assertDamageReceived(playerA, dreadmaw, 4); // now controlled by playerA
        assertLife(playerB, 20 - 6);
        assertPermanentCount(playerA, dreadmaw, 1);
    }

    @Test
    public void test_ChapterI_ControlReturnsAtEndOfTurn() {
        addCard(Zone.HAND, playerA, saga);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 3);
        addCard(Zone.BATTLEFIELD, playerB, dreadmaw);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, saga);
        addTarget(playerA, dreadmaw);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertPermanentCount(playerB, dreadmaw, 1);
    }
}
