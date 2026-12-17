package org.mage.test.serverside;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.view.CardView;
import mage.view.GameView;
import mage.view.PlayerView;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * GUI tests: card views tell who controls a permanent, spell or stack ability
 *
 * @author Alex Alvarez
 */
public class CardViewControllerTest extends CardTestPlayerBase {

    @Test
    public void test_ControllerOfSpellsAbilitiesAndPermanents() {
        addCard(Zone.HAND, playerA, "Lightning Bolt", 1);
        addCard(Zone.HAND, playerA, "Grizzly Bears", 1);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 1);
        // {T}: Prodigal Pyromancer deals 1 damage to any target.
        addCard(Zone.BATTLEFIELD, playerB, "Prodigal Pyromancer", 1);

        // A casts a spell, B answers with an ability: the stack holds one object of each player
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        activateAbility(1, PhaseStep.PRECOMBAT_MAIN, playerB, "{T}: {this} deals 1 damage", playerA);

        runCode("controllers", 1, PhaseStep.PRECOMBAT_MAIN, playerB, (info, player, game) -> {
            GameView gameView = getGameView(player);
            Assert.assertEquals("stack", 2, gameView.getStack().size());

            CardView spell = gameView.getStack().values().stream()
                    .filter(view -> view.getName().equals("Lightning Bolt"))
                    .findFirst().orElse(null);
            Assert.assertNotNull("spell on the stack", spell);
            Assert.assertEquals("spell controller", playerA.getId(), spell.getControllerId());
            Assert.assertEquals("spell controller", playerA.getName(), spell.getControllerName());

            CardView ability = gameView.getStack().values().stream()
                    .filter(view -> view != spell)
                    .findFirst().orElse(null);
            Assert.assertNotNull("ability on the stack", ability);
            Assert.assertEquals("ability controller", playerB.getId(), ability.getControllerId());
            Assert.assertEquals("ability controller", playerB.getName(), ability.getControllerName());

            PlayerView viewOfB = gameView.getPlayers().stream()
                    .filter(view -> view.getPlayerId().equals(playerB.getId()))
                    .findFirst().orElse(null);
            Assert.assertNotNull(viewOfB);
            CardView permanent = viewOfB.getBattlefield().values().stream().findFirst().orElse(null);
            Assert.assertNotNull("permanent", permanent);
            Assert.assertEquals("permanent controller", playerB.getName(), permanent.getControllerName());
        });

        // a card in hand has no controller
        runCode("hand", 1, PhaseStep.POSTCOMBAT_MAIN, playerA, (info, player, game) -> {
            CardView card = getGameView(player).getMyHand().values().stream().findFirst().orElse(null);
            Assert.assertNotNull("card in hand", card);
            Assert.assertNull("card in hand", card.getControllerId());
        });

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertLife(playerA, 20 - 1);
        assertLife(playerB, 20 - 3);
    }
}
