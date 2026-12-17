package org.mage.test.cards.single.hob;

import mage.abilities.keyword.HexproofAbility;
import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class OldFatSpiderCantSeeMeTest extends CardTestPlayerBase {

    private static final String spider = "Old Fat Spider Can't See Me";

    @Test
    public void test_ChapterI_Hexproof_ChapterII_PreventsDamage() {
        // I -- Target creature you control gains hexproof for as long as this Saga remains on the battlefield.
        // II -- Prevent all damage that would be dealt by up to one target creature for as long as this Saga
        // remains on the battlefield.
        addCard(Zone.HAND, playerA, spider);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 3);
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, spider);
        addTarget(playerA, "Grizzly Bears"); // chapter I

        checkAbility("after I", 1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Grizzly Bears", HexproofAbility.class, true);

        // turn 3, chapter II
        addTarget(playerA, "Hill Giant");

        attack(4, playerB, "Hill Giant", playerA);

        setStrictChooseMode(true);
        setStopAt(4, PhaseStep.END_TURN);
        execute();

        assertLife(playerA, 20);
        assertAbility(playerA, "Grizzly Bears", HexproofAbility.getInstance(), true);
    }
}
