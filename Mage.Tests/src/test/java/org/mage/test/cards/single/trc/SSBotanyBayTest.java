package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class SSBotanyBayTest extends CardTestPlayerBase {

    private static final String botanyBay = "S.S. Botany Bay";

    @Test
    public void test_ExileThenCombatDamage_ReturnsOwnCreatureCards() {
        // {T}: Each opponent exiles a card from their graveyard. You may exile a card from your graveyard.
        // STATION 8+ Flying; Whenever S.S. Botany Bay deals combat damage to a player, return each creature card
        // you own exiled with it to the battlefield. 3/5
        addCard(Zone.BATTLEFIELD, playerA, botanyBay);
        addCard(Zone.GRAVEYARD, playerA, "Grizzly Bears");
        addCard(Zone.GRAVEYARD, playerA, "Lightning Bolt");
        addCard(Zone.GRAVEYARD, playerB, "Hill Giant");
        addCard(Zone.GRAVEYARD, playerB, "Shock");

        addCounters(1, PhaseStep.UPKEEP, playerA, botanyBay, CounterType.CHARGE, 8);

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{T}: Each opponent");
        setChoice(playerB, "Hill Giant");
        setChoice(playerA, "Grizzly Bears");

        checkExileCount("bears exiled", 1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Grizzly Bears", 1);
        checkExileCount("giant exiled", 1, PhaseStep.POSTCOMBAT_MAIN, playerB, "Hill Giant", 1);

        attack(3, playerA, botanyBay);

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_COMBAT);
        execute();

        assertLife(playerB, 20 - 3);
        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertExileCount(playerB, "Hill Giant", 1);
        assertGraveyardCount(playerA, "Lightning Bolt", 1);
    }
}
