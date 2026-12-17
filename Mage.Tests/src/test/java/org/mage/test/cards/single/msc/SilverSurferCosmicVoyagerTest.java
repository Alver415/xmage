package org.mage.test.cards.single.msc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.player.TestPlayer;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class SilverSurferCosmicVoyagerTest extends CardTestPlayerBase {

    private static final String surfer = "Silver Surfer, Cosmic Voyager";

    @Test
    public void test_FlickerAtEndStep_LandReturnsTapped() {
        // When Silver Surfer enters, exile any number of other target permanents you control. Return those cards to
        // the battlefield under their owner's control at the beginning of the next end step. If a land enters this
        // way, it enters tapped.
        addCard(Zone.HAND, playerA, surfer);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 6);
        addCard(Zone.BATTLEFIELD, playerA, "Forest");
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");

        activateManaAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{T}: Add {U}", 6);
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, surfer);
        addTarget(playerA, "Grizzly Bears^Forest");
        addTarget(playerA, TestPlayer.TARGET_SKIP);

        checkPermanentCount("exiled", 1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Grizzly Bears", 0);
        checkPermanentCount("exiled", 1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Forest", 0);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.PRECOMBAT_MAIN);
        execute();

        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertPermanentCount(playerA, "Forest", 1);
        assertTapped("Forest", true);
        assertTapped("Grizzly Bears", false);
    }
}
