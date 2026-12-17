package org.mage.test.cards.single.psdg;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class SajisTorrentTest extends CardTestPlayerBase {

    @Test
    public void test_TapsZeroToFiveCreatures() {
        // Tap X creatures, where X is a number from 0 to 5 chosen at random.
        // The number is random, so the creatures to tap are chosen by the AI (no strict choose mode).
        addCard(Zone.HAND, playerA, "Saji's Torrent");
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears", 7);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Saji's Torrent");

        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertGraveyardCount(playerA, "Saji's Torrent", 1);
        long tapped = currentGame.getBattlefield().getAllActivePermanents(playerB.getId())
                .stream().filter(p -> p.isTapped()).count();
        Assert.assertTrue("tapped count must be 0..5, but was " + tapped, tapped >= 0 && tapped <= 5);
    }
}
