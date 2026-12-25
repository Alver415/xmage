package org.mage.test.timeline;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.game.Game;
import mage.game.GameFingerprint;
import mage.game.timeline.TimelineBranch;
import mage.game.timeline.TimelinePosition;
import mage.game.timeline.TimelineRecord;
import mage.game.timeline.TimelineRecordJson;
import mage.players.DecisionLog;
import mage.players.Player;
import mage.players.RecordingPlayer;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.player.TestPlayer;
import org.mage.test.serverside.base.CardTestPlayerBase;

import java.util.*;

/**
 * Saved timelines (see mage.game.timeline.TimelineRecord): a game's whole timeline written as JSON, read back, and
 * loaded into a new game that starts the same way, which replays it to the saved point.
 */
public class TimelineRecordTest extends CardTestPlayerBase {

    // TimelineSeekTest's bolt game: B bolted on branch 0, then back to turn 1 and A bolted instead (branch 1)
    private void playTwoBranches() {
        gameOptions.timelineEnabled = true;
        keepStartCopy = true;
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 1);
        addCard(Zone.HAND, playerA, "Lightning Bolt", 1);

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);

        timelineSeek(3, PhaseStep.PRECOMBAT_MAIN, playerA, 1, PhaseStep.PRECOMBAT_MAIN);
        rollbackAfterActionsStart();
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerA);
        rollbackAfterActionsEnd();

        setStrictChooseMode(true);
        setStopAt(3, PhaseStep.END_TURN);
        execute();
        assertLife(playerA, 20 - 3);
        assertLife(playerB, 20);
    }

    // the game as it was right before it started, with the record loaded: its players only pass once it is live
    private Game load(TimelineRecord record) {
        Game game = startCopy;
        for (Player player : game.getPlayers().values()) {
            TestPlayer testPlayer = (TestPlayer) RecordingPlayer.unwrap(player);
            testPlayer.getActions().clear();
            testPlayer.setInitialTurns(0); // a static counter, used up by the first game
        }
        game.loadTimeline(record);
        game.start(playerA.getId());
        return game;
    }

    private static int life(Game game, Player player) {
        return game.getPlayer(player.getId()).getLife();
    }

    @Test
    public void test_WrittenAndReadBack_SameRecord() {
        playTwoBranches();
        TimelineRecord record = currentGame.getTimeline().record();
        Assert.assertEquals(2, record.getBranches().size());
        String json = TimelineRecordJson.write(record);
        Assert.assertEquals("read back, it writes the same", json, TimelineRecordJson.write(TimelineRecordJson.read(json)));
        Assert.assertEquals(record.getPosition(), TimelineRecordJson.read(json).getPosition());
    }

    @Test
    public void test_Loaded_ReplaysToTheSameGame() {
        playTwoBranches();
        String fingerprint = GameFingerprint.of(currentGame);
        TimelineRecord record = TimelineRecordJson.read(TimelineRecordJson.write(currentGame.getTimeline().record()));

        Game loaded = load(record);

        Assert.assertEquals("the same game, ids and all", fingerprint, GameFingerprint.of(loaded));
        Assert.assertEquals(20 - 3, life(loaded, playerA));
        Assert.assertEquals(20, life(loaded, playerB));
        List<TimelineBranch> branches = loaded.getTimeline().getBranches();
        Assert.assertEquals("every branch is back", 2, branches.size());
        for (TimelineBranch branch : currentGame.getTimeline().getBranches()) {
            TimelineBranch again = loaded.getTimeline().getBranch(branch.getId());
            Assert.assertEquals(branch.getParentId(), again.getParentId());
            Assert.assertEquals(branch.getForkPoint(), again.getForkPoint());
            Assert.assertEquals(branch.getPointCount(), again.getPointCount());
            for (int i = 0; i < branch.getPointCount(); i++) {
                Assert.assertEquals(branch.getPoint(i).getTurn(), again.getPoint(i).getTurn());
                Assert.assertEquals(branch.getPoint(i).getDecision(), again.getPoint(i).getDecision());
                Assert.assertEquals(branch.getPoint(i).getLog(), again.getPoint(i).getLog());
            }
        }
        Assert.assertEquals(currentGame.getTimeline().getPosition(), loaded.getTimeline().getPosition());
    }

    @Test
    public void test_LoadedAtAnotherBranch_PlaysOnFromThere() {
        playTwoBranches();
        TimelineRecord record = currentGame.getTimeline().record();
        TimelineBranch first = currentGame.getTimeline().getBranch(0);

        // the end of branch 0: turn 3, B bolted, where the seek was asked
        Game loaded = load(record.at(new TimelinePosition(0, first.getPointCount())));

        Assert.assertEquals(20, life(loaded, playerA));
        Assert.assertEquals(20 - 3, life(loaded, playerB));
        Assert.assertEquals("the other branch is kept", 2, loaded.getTimeline().getBranches().size());
        Assert.assertEquals("played on along branch 0", 0, loaded.getTimeline().getPosition().getBranch());
        Assert.assertTrue("live: it recorded the passes after the saved point",
                loaded.getTimeline().getBranch(0).getPointCount() > first.getPointCount());
    }

    @Test
    public void test_OtherPlayers_TakeTheRecordedPlayersPlaces() {
        playTwoBranches();
        TimelineRecord record = currentGame.getTimeline().record();
        List<UUID> others = new ArrayList<>();
        record.getPlayers().forEach(id -> others.add(UUID.randomUUID()));

        String json = TimelineRecordJson.write(record.withPlayers(others));

        for (UUID old : record.getPlayers()) {
            Assert.assertFalse("no trace of " + old, json.contains(old.toString()));
        }
        for (UUID other : others) {
            Assert.assertTrue(json.contains(other.toString()));
        }
    }

    @Test
    public void test_OnlyPlainValuesAreKept() {
        TimelineRecord.Branch branch = new TimelineRecord.Branch(0, -1, 0, 0, Collections.singletonList(
                DecisionLog.Entry.of(DecisionLog.Kind.BEGIN, UUID.randomUUID(), "priority",
                        Collections.singletonList(new Date()))), Collections.emptyList());
        TimelineRecord record = new TimelineRecord(1, 2, Collections.emptyList(), Collections.emptySet(), null, Collections.singletonList(branch),
                new TimelinePosition(0, 0));
        try {
            TimelineRecordJson.write(record);
            Assert.fail("a Date is not a value decisions record");
        } catch (IllegalArgumentException expected) {
        }

        String foreign = "{\"format\":1,\"randomSeed\":\"1\",\"idSeed\":\"2\",\"players\":[],\"branches\":[{\"id\":0,"
                + "\"parent\":-1,\"forkPoint\":0,\"forkEntry\":0,\"entries\":[{\"k\":\"BEGIN\",\"p\":null,\"n\":\"x\","
                + "\"v\":[{\"enum\":\"java.lang.Thread$State\",\"name\":\"NEW\"}]}],\"points\":[]}],"
                + "\"position\":{\"branch\":0,\"point\":0}}";
        try {
            TimelineRecordJson.read(foreign);
            Assert.fail("only XMage's own enums are read");
        } catch (IllegalArgumentException expected) {
        }
    }
}
