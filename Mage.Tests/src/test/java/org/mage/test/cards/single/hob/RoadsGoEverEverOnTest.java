package org.mage.test.cards.single.hob;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class RoadsGoEverEverOnTest extends CardTestPlayerBase {

    private static final String roads = "Roads Go Ever, Ever On";

    @Test
    public void test_ChapterI_ExilesPlains_ChapterII_ReturnsOne() {
        // I -- Search your library for up to two basic Plains cards, exile them, then shuffle. You gain 2 life.
        // II, III -- Put a card exiled with this Saga into its owner's hand.
        removeAllCardsFromLibrary(playerA);
        addCard(Zone.LIBRARY, playerA, "Plains", 2);
        addCard(Zone.LIBRARY, playerA, "Island", 5);
        addCard(Zone.HAND, playerA, roads);
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 2);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, roads);
        addTarget(playerA, "Plains^Plains"); // search

        checkExileCount("after I", 1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Plains", 2);
        checkLife("after I", 1, PhaseStep.POSTCOMBAT_MAIN, playerA, 20 + 2);

        // turn 3, chapter II
        setChoice(playerA, "Plains"); // card to put into hand

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_TURN);
        execute();

        assertExileCount(playerA, "Plains", 1);
        assertHandCount(playerA, "Plains", 1);
    }

    @Test
    public void test_ChapterIV_AttackBoostsTarget() {
        // IV -- Whenever you attack this turn, target creature you control gets +1/+1 until end of turn
        // for each Plains you control.
        removeAllCardsFromLibrary(playerA);
        addCard(Zone.LIBRARY, playerA, "Plains", 2);
        addCard(Zone.LIBRARY, playerA, "Island", 10);
        addCard(Zone.HAND, playerA, roads);
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Grizzly Bears");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, roads);
        addTarget(playerA, "Plains^Plains"); // search

        // turn 3, chapter II
        setChoice(playerA, "Plains");
        // turn 5, chapter III
        setChoice(playerA, "Plains");

        // turn 7, chapter IV
        attack(7, playerA, "Grizzly Bears", playerB);
        addTarget(playerA, "Grizzly Bears"); // delayed trigger target

        setStrictChooseMode(true);
        setStopAt(7, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, roads, 1);
        assertHandCount(playerA, "Plains", 2);
        assertLife(playerB, 20 - 4); // 2/2 gets +2/+2 for two Plains
    }
}
