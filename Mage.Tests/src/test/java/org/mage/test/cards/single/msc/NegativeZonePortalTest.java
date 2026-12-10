package org.mage.test.cards.single.msc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class NegativeZonePortalTest extends CardTestPlayerBase {

    private static final String portal = "Negative Zone Portal";

    @Test
    public void test_ExileCreatureCard_Draws() {
        // {2}, {T}: Exile target card from an opponent's graveyard. If it's a creature card, draw a card.
        addCard(Zone.BATTLEFIELD, playerA, portal);
        addCard(Zone.BATTLEFIELD, playerA, "Wastes", 2);
        addCard(Zone.GRAVEYARD, playerB, "Grizzly Bears");
        addCard(Zone.GRAVEYARD, playerB, "Lightning Bolt");

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{2}, {T}: Exile", "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertExileCount(playerB, "Grizzly Bears", 1);
        assertHandCount(playerA, 1);
    }

    @Test
    public void test_ExileNoncreatureCard_NoDraw() {
        addCard(Zone.BATTLEFIELD, playerA, portal);
        addCard(Zone.BATTLEFIELD, playerA, "Wastes", 2);
        addCard(Zone.GRAVEYARD, playerB, "Grizzly Bears");
        addCard(Zone.GRAVEYARD, playerB, "Lightning Bolt");

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{2}, {T}: Exile", "Lightning Bolt");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertExileCount(playerB, "Lightning Bolt", 1);
        assertHandCount(playerA, 0);
    }
}
