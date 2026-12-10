package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestCommanderDuelBase;

/**
 * @author Claude
 */
public class QueensDiamondTest extends CardTestCommanderDuelBase {

    private static final String diamond = "Queen's Diamond";

    @Test
    public void test_ManaPerChargeCounter_OnlyForCommander() {
        // {T}: Choose a color. Add one mana of that color for each charge counter on Queen's Diamond.
        // Spend this mana only to cast your commander.
        addCard(Zone.BATTLEFIELD, playerA, diamond);
        addCard(Zone.COMMAND, playerA, "Hill Giant"); // {3}{R}
        addCard(Zone.HAND, playerA, "Grizzly Bears");

        addCounters(1, PhaseStep.UPKEEP, playerA, diamond, CounterType.CHARGE, 4);

        checkPlayableAbility("normal spell", 1, PhaseStep.PRECOMBAT_MAIN, playerA, "Cast Grizzly Bears", false);
        checkPlayableAbility("commander", 1, PhaseStep.PRECOMBAT_MAIN, playerA, "Cast Hill Giant", true);

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{T}: Choose a color");
        setChoice(playerA, "Red");
        checkManaPool("mana", 1, PhaseStep.PRECOMBAT_MAIN, playerA, "R", 4);
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Hill Giant");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, "Hill Giant", 1);
    }
}
