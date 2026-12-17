package org.mage.test.cards.single.hob;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class GalionElvenkingsButlerTest extends CardTestPlayerBase {

    private static final String galion = "Galion, Elvenking's Butler"; // 4/4

    @Test
    public void test_Attack_TargetBecomesGalionsSize() {
        // Whenever Galion attacks, choose up to one other target creature you control. Its base power and
        // toughness become equal to Galion's power and toughness until end of turn.
        addCard(Zone.BATTLEFIELD, playerA, galion);
        addCard(Zone.BATTLEFIELD, playerA, "Memnite"); // 1/1

        attack(1, playerA, galion, playerB);
        addTarget(playerA, "Memnite");

        checkPT("during turn", 1, PhaseStep.END_COMBAT, playerA, "Memnite", 4, 4);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.UPKEEP);
        execute();

        assertPowerToughness(playerA, "Memnite", 1, 1);
        assertLife(playerB, 20 - 4);
    }
}
