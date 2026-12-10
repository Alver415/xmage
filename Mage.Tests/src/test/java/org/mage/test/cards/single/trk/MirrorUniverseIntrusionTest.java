package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.abilities.keyword.MenaceAbility;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class MirrorUniverseIntrusionTest extends CardTestPlayerBase {

    private static final String intrusion = "Mirror Universe Intrusion";

    @Test
    public void test_NotKicked_CopyTargetCreature() {
        // Create a token that's a copy of target creature an opponent controls, except it has menace.
        addCard(Zone.HAND, playerA, intrusion);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Swamp", 1);
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerB, "Craw Wurm");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, intrusion);
        setChoice(playerA, false); // no kicker
        addTarget(playerA, "Grizzly Bears");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertPermanentCount(playerA, "Craw Wurm", 0);
        assertAbility(playerA, "Grizzly Bears", new MenaceAbility(false), true);
    }

    @Test
    public void test_Kicked_CopyEachCreatureTargetOpponentControls() {
        // If this spell was kicked, instead for each creature target opponent controls, create a token that's a copy
        // of that creature, except it has menace.
        addCard(Zone.HAND, playerA, intrusion);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 5);
        addCard(Zone.BATTLEFIELD, playerA, "Swamp", 4);
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears");
        addCard(Zone.BATTLEFIELD, playerB, "Craw Wurm");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, intrusion);
        setChoice(playerA, true); // kicker
        addTarget(playerA, playerB);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertPermanentCount(playerA, "Craw Wurm", 1);
        assertAbility(playerA, "Craw Wurm", new MenaceAbility(false), true);
    }
}
