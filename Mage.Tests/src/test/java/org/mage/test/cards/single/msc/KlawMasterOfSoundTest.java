package org.mage.test.cards.single.msc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.abilities.keyword.IndestructibleAbility;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * @author Claude
 */
public class KlawMasterOfSoundTest extends CardTestPlayerBase {

    private static final String klaw = "Klaw, Master of Sound";

    @Test
    public void test_CombatDamage_ExileAndPlayWithAnyMana_GainsIndestructible() {
        // Whenever Klaw deals combat damage to a player, look at the top card of that player's library, then exile it
        // face down. You may play it for as long as it remains exiled. Mana of any type can be spent to cast a spell
        // this way.
        // Whenever you play a card from exile, Klaw gains indestructible until end of turn.
        skipInitShuffling();
        addCard(Zone.BATTLEFIELD, playerA, klaw); // 3/3
        addCard(Zone.BATTLEFIELD, playerA, "Swamp");
        addCard(Zone.LIBRARY, playerB, "Lightning Bolt");

        attack(1, playerA, klaw, playerB);
        castSpell(1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Lightning Bolt", playerB);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertLife(playerB, 20 - 3 - 3);
        assertGraveyardCount(playerB, "Lightning Bolt", 1);
        assertAbility(playerA, klaw, IndestructibleAbility.getInstance(), true);
    }
}
