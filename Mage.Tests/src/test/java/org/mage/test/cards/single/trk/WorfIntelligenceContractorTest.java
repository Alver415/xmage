package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.constants.SubType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class WorfIntelligenceContractorTest extends CardTestPlayerBase {

    private static final String worf = "Worf, Intelligence Contractor";

    @Test
    public void test_Etb_StealCreature() {
        // When Worf enters, for each opponent, gain control of up to one target creature that player controls with
        // mana value 3 or less until end of turn. Untap those creatures. Until end of turn, they become Warriors in
        // addition to their other types and gain haste.
        addCard(Zone.HAND, playerA, worf);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 3);
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerB, "Craw Wurm"); // mana value 6, can't be targeted

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, worf);
        addTarget(playerA, "Grizzly Bears");
        attack(1, playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertSubtype("Grizzly Bears", SubType.WARRIOR);
        assertLife(playerB, 20 - 2);
    }
}
