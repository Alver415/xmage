package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class AllGoodThingsTest extends CardTestPlayerBase {

    private static final String saga = "All Good Things...";

    @Test
    public void test_ExiledCardsShareType_GainTenLife() {
        // I, II, III -- Draw two cards, then exile a card from your hand.
        // IV -- If all cards exiled with this Saga share a card type, you gain 10 life.
        skipInitShuffling();
        addCard(Zone.HAND, playerA, saga);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 3);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);
        addCard(Zone.LIBRARY, playerA, "Grizzly Bears", 12);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, saga);
        setChoice(playerA, "Grizzly Bears"); // chapter I exile
        setChoice(playerA, "Grizzly Bears"); // chapter II exile
        setChoice(playerA, "Grizzly Bears"); // chapter III exile

        setStrictChooseMode(true);
        setStopAt(7, PhaseStep.END_TURN);
        execute();

        assertExileCount(playerA, "Grizzly Bears", 3);
        assertLife(playerA, 20 + 10);
        assertGraveyardCount(playerA, saga, 1);
    }
}
