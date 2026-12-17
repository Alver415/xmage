package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.player.TestPlayer;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class ThePromiseOfKahlessTest extends CardTestPlayerBase {

    private static final String promise = "The Promise of Kahless";

    @Test
    public void test_SacrificeWarrior_ReturnsOtherWarriors() {
        // You may sacrifice a Klingon or Warrior. If you do, return all other Klingon and Warrior creature cards
        // from your graveyard to the battlefield.
        addCard(Zone.HAND, playerA, promise);
        addCard(Zone.BATTLEFIELD, playerA, "Swamp", 5);
        addCard(Zone.BATTLEFIELD, playerA, "Elvish Warrior");
        addCard(Zone.BATTLEFIELD, playerA, "Goblin Piker");
        addCard(Zone.GRAVEYARD, playerA, "Goblin Piker");
        addCard(Zone.GRAVEYARD, playerA, "Grizzly Bears");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, promise);
        setChoice(playerA, "Elvish Warrior"); // sacrifice

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, "Elvish Warrior", 1);
        assertPermanentCount(playerA, "Goblin Piker", 2);
        assertGraveyardCount(playerA, "Grizzly Bears", 1);
    }

    @Test
    public void test_NoSacrifice_NothingReturns() {
        addCard(Zone.HAND, playerA, promise);
        addCard(Zone.BATTLEFIELD, playerA, "Swamp", 5);
        addCard(Zone.BATTLEFIELD, playerA, "Elvish Warrior");
        addCard(Zone.GRAVEYARD, playerA, "Goblin Piker");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, promise);
        setChoice(playerA, TestPlayer.CHOICE_SKIP);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, "Elvish Warrior", 1);
        assertGraveyardCount(playerA, "Goblin Piker", 1);
    }
}
