package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.player.TestPlayer;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class GenesisDeviceTest extends CardTestPlayerBase {

    private static final String device = "Genesis Device";

    @Test
    public void test_Etb_SearchBasicLand() {
        // When Genesis Device enters, search your library for a basic land card or Planet card, put it onto the
        // battlefield tapped, then shuffle.
        addCard(Zone.HAND, playerA, device);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 3);
        addCard(Zone.LIBRARY, playerA, "Plains");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, device);
        addTarget(playerA, "Plains");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, "Plains", 1);
        assertTapped("Plains", true);
    }

    @Test
    public void test_Activated_SacrificeLandsSearchThatMany() {
        // {3}{G}{G}, {T}, Sacrifice Genesis Device: Sacrifice any number of lands you control, then search your
        // library for up to that many land cards, put them onto the battlefield tapped, then shuffle.
        addCard(Zone.BATTLEFIELD, playerA, device);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 5);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 2);
        addCard(Zone.LIBRARY, playerA, "Island", 2);

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{3}{G}{G}, {T}, Sacrifice");
        setChoice(playerA, "Mountain^Mountain"); // sacrifice
        setChoice(playerA, TestPlayer.CHOICE_SKIP);
        addTarget(playerA, "Island^Island");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, device, 1);
        assertPermanentCount(playerA, "Mountain", 0);
        assertPermanentCount(playerA, "Island", 2);
    }
}
