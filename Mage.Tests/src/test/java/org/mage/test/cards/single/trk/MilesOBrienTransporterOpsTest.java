package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.player.TestPlayer;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class MilesOBrienTransporterOpsTest extends CardTestPlayerBase {

    private static final String miles = "Miles O'Brien, Transporter Ops";

    @Test
    public void test_BounceThenDrawAtEndStep() {
        // When Miles O'Brien enters, return up to one other target creature or artifact you control to its owner's hand.
        // At the beginning of each end step, if a permanent was returned to your hand from the battlefield this turn, draw a card.
        addCard(Zone.HAND, playerA, miles);
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 3);
        addCard(Zone.BATTLEFIELD, playerA, "Memnite");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, miles);
        addTarget(playerA, "Memnite");

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertHandCount(playerA, "Memnite", 1);
        assertHandCount(playerA, 2);
    }

    @Test
    public void test_NoBounce_NoDraw() {
        addCard(Zone.HAND, playerA, miles);
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 3);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, miles);
        addTarget(playerA, TestPlayer.TARGET_SKIP); // no other creature or artifact

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertHandCount(playerA, 0);
    }
}
