package org.mage.test.cards.single.msc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class HulksThunderclapTest extends CardTestPlayerBase {

    private static final String thunderclap = "Hulk's Thunderclap";
    private static final String abomination = "Abomination, Irradiated Brute"; // 4/4 Gamma

    @Test
    public void test_Beheld_DamageAndDestroy() {
        // As an additional cost to cast this spell, you may behold a Gamma creature.
        // Target creature you control deals damage equal to its power to another target creature. If this spell's
        // additional cost was paid, destroy target noncreature artifact or noncreature enchantment.
        addCard(Zone.HAND, playerA, thunderclap);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 2);
        addCard(Zone.BATTLEFIELD, playerA, abomination);
        addCard(Zone.BATTLEFIELD, playerA, "Gamma Grotesque");
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant");
        addCard(Zone.BATTLEFIELD, playerB, "Icy Manipulator");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, thunderclap);
        setChoice(playerA, true); // behold
        setChoice(playerA, abomination); // Gamma to behold
        addTarget(playerA, abomination);
        addTarget(playerA, "Hill Giant");
        addTarget(playerA, "Icy Manipulator");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerB, "Hill Giant", 1);
        assertGraveyardCount(playerB, "Icy Manipulator", 1);
        assertPermanentCount(playerA, abomination, 1);
    }

    @Test
    public void test_NotBeheld_OnlyDamage() {
        addCard(Zone.HAND, playerA, thunderclap);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 2);
        addCard(Zone.BATTLEFIELD, playerA, abomination);
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant");
        addCard(Zone.BATTLEFIELD, playerB, "Icy Manipulator");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, thunderclap);
        setChoice(playerA, false); // don't behold
        addTarget(playerA, abomination);
        addTarget(playerA, "Hill Giant");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerB, "Hill Giant", 1);
        assertPermanentCount(playerB, "Icy Manipulator", 1);
    }
}
