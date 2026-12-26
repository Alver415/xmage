package org.mage.test.commander.duel;

import mage.constants.CommanderCardType;
import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.game.CastingCost;
import mage.view.GameView;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestCommanderDuelBase;

import java.util.List;
import java.util.UUID;

public class CommanderCastingCostTest extends CardTestCommanderDuelBase {

    @Test
    public void test_CastingCosts_HaveTheCommanderTax() {
        addCard(Zone.COMMAND, playerA, "Balduvian Bears"); // {1}{G}
        addCard(Zone.HAND, playerA, "Lightning Bolt");
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain");

        assertCommanderCost("before", "{1}{G}");
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Balduvian Bears");
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", "Balduvian Bears");
        setChoice(playerA, true); // back to the command zone
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        assertCommanderCost("after", "{3}{G}");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();

        assertCommandZoneCount(playerA, "Balduvian Bears", 1);
    }

    private void assertCommanderCost(String info, String cost) {
        runCode(info, 1, PhaseStep.PRECOMBAT_MAIN, playerA, (name, player, game) -> {
            // the test's deck has a commander too
            UUID bears = game.getCommandersIds(player, CommanderCardType.COMMANDER_OR_OATHBREAKER, false).stream()
                    .filter(id -> game.getCard(id).getName().equals("Balduvian Bears")).findFirst().get();
            List<CastingCost> ways = new GameView(game.getState(), game, player.getId(), null).getCastingCosts().get(bears);
            Assert.assertEquals(1, ways.size());
            Assert.assertEquals("{1}{G}", ways.get(0).getPrintedCost());
            Assert.assertEquals(cost, ways.get(0).getCost());
        });
    }
}
