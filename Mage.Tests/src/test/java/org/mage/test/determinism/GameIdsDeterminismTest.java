package org.mage.test.determinism;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.game.Game;
import mage.game.permanent.Permanent;
import mage.game.permanent.PermanentToken;
import mage.game.permanent.token.SoldierToken;
import mage.util.IdGenerator;
import mage.util.ObjectIds;
import mage.view.GameView;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Objects created by the rules get ids from the game's own IdGenerator (see ObjectIds), and work that is
 * not part of the rules (client views, playable checks) must not consume them.
 */
public class GameIdsDeterminismTest extends CardTestPlayerBase {

    private List<UUID> tokenIds(Game game) {
        return game.getBattlefield().getAllActivePermanents().stream()
                .filter(PermanentToken.class::isInstance)
                .map(Permanent::getId)
                .sorted()
                .collect(Collectors.toList());
    }

    @Test
    public void test_RulesObjectsUseGameIds() {
        // Create two 1/1 white Soldier creature tokens.
        addCard(Zone.HAND, playerA, "Raise the Alarm"); // {1}{W}
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 2);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Raise the Alarm");
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();

        List<UUID> tokens = tokenIds(currentGame);
        Assert.assertEquals(2, tokens.size());

        // the tokens' ids must be part of the game's own id sequence
        IdGenerator used = currentGame.getState().getIdGenerator();
        IdGenerator replay = new IdGenerator(used.getSeed());
        Set<UUID> sequence = new HashSet<>();
        for (long i = 0; i < used.getCount(); i++) {
            sequence.add(replay.next());
        }
        Assert.assertTrue("the game must have generated ids", used.getCount() > 0);
        Assert.assertTrue("tokens must get ids from the game's generator", sequence.containsAll(tokens));
        Assert.assertFalse("the game must not leave its generator on the thread", ObjectIds.isActive());
    }

    @Test
    public void test_SameStateSameIds() {
        setStopAt(1, PhaseStep.PRECOMBAT_MAIN);
        execute();

        // two copies continue the same id sequence: the same rules actions create the same objects
        long originalCount = currentGame.getState().getIdGenerator().getCount();
        Game first = currentGame.copy();
        Game second = currentGame.copy();
        for (Game game : new Game[]{first, second}) {
            try (ObjectIds.Scope ignored = ObjectIds.use(game.getState().getIdGenerator())) {
                new SoldierToken().putOntoBattlefield(2, game, null, playerA.getId());
            }
        }
        Assert.assertEquals(2, tokenIds(first).size());
        Assert.assertEquals(tokenIds(first), tokenIds(second));
        Assert.assertEquals("objects made in copies must not move the original's ids",
                originalCount, currentGame.getState().getIdGenerator().getCount());
    }

    @Test
    public void test_ViewsAndPlayableChecksConsumeNoIds() {
        addCard(Zone.HAND, playerA, "Raise the Alarm");
        addCard(Zone.HAND, playerA, "Lightning Bolt");
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 1);
        setStopAt(1, PhaseStep.PRECOMBAT_MAIN);
        execute();

        // the UI and the AI run these on the game thread while recording, but not while replaying
        IdGenerator ids = currentGame.getState().getIdGenerator();
        try (ObjectIds.Scope ignored = ObjectIds.use(ids)) {
            long before = ids.getCount();
            new GameView(currentGame.getState(), currentGame, playerA.getId(), null);
            new GameView(currentGame.getState(), currentGame, null, null);
            Assert.assertFalse(playerA.getPlayable(currentGame, true).isEmpty());
            playerA.getManaAvailable(currentGame);
            Assert.assertEquals("views and playable checks must not consume the game's ids", before, ids.getCount());
            Assert.assertTrue("the game's generator must be back after them", ObjectIds.isActive());
        }
    }

    @Test
    public void test_RestoreKeepsIdsUnique() {
        setStopAt(1, PhaseStep.PRECOMBAT_MAIN);
        execute();

        // ids are not rewound by undo/rollback: objects made after the restored point may survive outside the state
        IdGenerator ids = currentGame.getState().getIdGenerator();
        int bookmark = currentGame.bookmarkState();
        UUID beforeRestore;
        try (ObjectIds.Scope ignored = ObjectIds.use(ids)) {
            beforeRestore = ObjectIds.newId();
        }
        currentGame.restoreState(bookmark, "test");
        Assert.assertSame("restore must keep the live generator", ids, currentGame.getState().getIdGenerator());
        try (ObjectIds.Scope ignored = ObjectIds.use(ids)) {
            Assert.assertNotEquals(beforeRestore, ObjectIds.newId());
        }
    }
}
