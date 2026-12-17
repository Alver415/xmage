package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.abilities.keyword.TrampleAbility;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class GowronEagerForBattleTest extends CardTestPlayerBase {

    private static final String gowron = "Gowron, Eager for Battle";

    @Test
    public void test_SacrificeKlingon_DrawLoseLife() {
        // Whenever another creature dies, put a +1/+1 counter on Gowron.
        // Sacrifice another creature: Gowron gains trample until end of turn. If you sacrificed a Klingon this way,
        // you draw a card and lose 1 life.
        addCard(Zone.BATTLEFIELD, playerA, gowron);
        addCard(Zone.BATTLEFIELD, playerA, "Targ Wrangler"); // Klingon
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Sacrifice another creature");
        setChoice(playerA, "Targ Wrangler");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, "Targ Wrangler", 1);
        assertPowerToughness(playerA, gowron, 4, 4);
        assertAbility(playerA, gowron, TrampleAbility.getInstance(), true);
        assertHandCount(playerA, 1);
        assertLife(playerA, 20 - 1);
    }

    @Test
    public void test_SacrificeNonKlingon_NoDraw() {
        addCard(Zone.BATTLEFIELD, playerA, gowron);
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Sacrifice another creature");
        setChoice(playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, "Grizzly Bears", 1);
        assertPowerToughness(playerA, gowron, 4, 4);
        assertHandCount(playerA, 0);
        assertLife(playerA, 20);
    }
}
