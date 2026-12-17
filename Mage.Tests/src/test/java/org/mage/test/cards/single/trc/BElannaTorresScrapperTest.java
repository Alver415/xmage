package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class BElannaTorresScrapperTest extends CardTestPlayerBase {

    private static final String belanna = "B'Elanna Torres, Scrapper";

    @Test
    public void test_SurveilRevealArtifact_Draw() {
        // {2}, {T}: Surveil 2, then you may reveal the top card of your library. Draw a card if it's an artifact
        // card. If you don't draw a card this way, put two +1/+1 counters on B'Elanna Torres.
        addCard(Zone.BATTLEFIELD, playerA, belanna);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);
        addCard(Zone.LIBRARY, playerA, "Mind Stone");
        addCard(Zone.LIBRARY, playerA, "Shock");
        addCard(Zone.LIBRARY, playerA, "Lightning Bolt");
        skipInitShuffling();

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{2}, {T}");
        addTarget(playerA, "Lightning Bolt^Shock"); // surveil both into graveyard
        setChoice(playerA, true); // reveal

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, "Lightning Bolt", 1);
        assertGraveyardCount(playerA, "Shock", 1);
        assertHandCount(playerA, "Mind Stone", 1);
        assertCounterCount(playerA, belanna, CounterType.P1P1, 0);
    }

    @Test
    public void test_DontReveal_Counters() {
        addCard(Zone.BATTLEFIELD, playerA, belanna);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);
        addCard(Zone.LIBRARY, playerA, "Mind Stone");
        addCard(Zone.LIBRARY, playerA, "Shock");
        addCard(Zone.LIBRARY, playerA, "Lightning Bolt");
        skipInitShuffling();

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{2}, {T}");
        addTarget(playerA, "Lightning Bolt^Shock"); // surveil both into graveyard
        setChoice(playerA, false); // don't reveal

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertHandCount(playerA, 0);
        assertCounterCount(playerA, belanna, CounterType.P1P1, 2);
        assertPowerToughness(playerA, belanna, 4, 4);
    }
}
