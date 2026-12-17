package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class IsolinearProcessorTest extends CardTestPlayerBase {

    private static final String processor = "Isolinear Processor";

    @Test
    public void test_Mana_CanCastArtifactSpell() {
        // {T}: Add {C}. Spend this mana only to cast an artifact spell or activate an ability of an artifact source.
        addCard(Zone.BATTLEFIELD, playerA, processor);
        addCard(Zone.HAND, playerA, "Sol Ring"); // {1}

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Sol Ring");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, "Sol Ring", 1);
    }

    @Test
    public void test_Loot() {
        // {2}, {T}: Draw a card, then discard a card.
        addCard(Zone.BATTLEFIELD, playerA, processor);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 2);
        addCard(Zone.HAND, playerA, "Lightning Bolt");

        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{2}, {T}: Draw");
        setChoice(playerA, "Lightning Bolt"); // discard

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, "Lightning Bolt", 1);
        assertHandCount(playerA, 1);
    }
}
