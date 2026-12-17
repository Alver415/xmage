package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import mage.game.permanent.Permanent;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class PeaceInOurTimeTest extends CardTestPlayerBase {

    @Test
    public void test_DrawAndCantAttack() {
        // At the beginning of combat on each player's turn, that player may draw a card. If they do, they can't
        // attack this turn and you put a peace counter on this enchantment.
        addCard(Zone.BATTLEFIELD, playerA, "Peace in Our Time");
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");

        setChoice(playerA, false); // turn 1: playerA declines
        setChoice(playerB, true); // turn 2: playerB draws

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.DECLARE_ATTACKERS);
        execute();

        assertHandCount(playerA, 0);
        assertHandCount(playerB, 2); // draw step + Peace in Our Time
        assertCounterCount(playerA, "Peace in Our Time", CounterType.PEACE, 1);
        Permanent bears = getPermanent("Grizzly Bears", playerB);
        Assert.assertFalse("Grizzly Bears must not be able to attack", bears.canAttack(playerA.getId(), currentGame));
    }

    @Test
    public void test_WinWithTwelveCounters() {
        // At the beginning of your upkeep, if this enchantment has twelve or more peace counters on it, you win the game.
        addCard(Zone.BATTLEFIELD, playerA, "Peace in Our Time");
        addCounters(1, PhaseStep.UPKEEP, playerA, "Peace in Our Time", CounterType.PEACE, 11);

        setChoice(playerA, false); // turn 1: playerA declines
        setChoice(playerB, true); // turn 2: playerB draws -> 12th counter

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.DRAW);
        execute();

        assertCounterCount(playerA, "Peace in Our Time", CounterType.PEACE, 12);
        assertWonTheGame(playerA);
    }
}
