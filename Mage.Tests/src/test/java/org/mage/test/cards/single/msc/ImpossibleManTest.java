package org.mage.test.cards.single.msc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.abilities.keyword.FlyingAbility;
import mage.abilities.keyword.VigilanceAbility;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class ImpossibleManTest extends CardTestPlayerBase {

    private static final String impossible = "Impossible Man";

    @Test
    public void test_BecomesCopyKeepsName() {
        // {2}{U}: Impossible Man becomes a copy of another target permanent until end of turn, except his name is
        // Impossible Man.
        addCard(Zone.BATTLEFIELD, playerA, impossible); // 1/4
        addCard(Zone.BATTLEFIELD, playerA, "Island", 3);
        addCard(Zone.BATTLEFIELD, playerB, "Serra Angel"); // 4/4 flying, vigilance

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{2}{U}:", "Serra Angel");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();

        assertPermanentCount(playerA, impossible, 1);
        assertPowerToughness(playerA, impossible, 4, 4);
        assertAbility(playerA, impossible, VigilanceAbility.getInstance(), true);
        assertAbility(playerA, impossible, FlyingAbility.getInstance(), true);
    }
}
