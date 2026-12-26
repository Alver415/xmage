package org.mage.test.serverside.tournament;

import mage.cards.decks.Deck;
import mage.game.FreeForAllType;
import mage.game.draft.DraftOptions;
import mage.game.match.MatchType;
import mage.game.tournament.LimitedOptions;
import mage.game.tournament.TournamentOptions;
import mage.game.tournament.TournamentOptionsCheck;
import mage.game.tournament.TournamentType;
import mage.players.PlayerType;
import mage.tournament.BoosterDraftEliminationCubeTournamentType;
import mage.tournament.BoosterDraftEliminationTournamentType;
import mage.tournament.RandomBoosterDraftEliminationTournamentType;
import mage.tournament.SealedEliminationTournamentType;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.serverside.base.MageTestPlayerBase;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class TournamentOptionsCheckTest extends MageTestPlayerBase {

    private static final MatchType FREE_FOR_ALL = new FreeForAllType();

    // fits each limited type: four players in one game, three sets
    private static TournamentOptions options() {
        TournamentOptions options = new TournamentOptions("test", "Free For All", true);
        options.getMatchOptions().setDeckType("Limited");
        options.getPlayerTypes().addAll(Collections.nCopies(4, PlayerType.HUMAN));
        DraftOptions draftOptions = new DraftOptions();
        draftOptions.setTiming(DraftOptions.TimingOption.REGULAR);
        draftOptions.getSetCodes().addAll(Arrays.asList("DOM", "DOM", "M19"));
        options.setLimitedOptions(draftOptions);
        options.setTimelineEnabled(true);
        return options;
    }

    private static DraftOptions draftOptions(TournamentOptions options) {
        return (DraftOptions) options.getLimitedOptions();
    }

    private static List<String> problems(TournamentOptions options, TournamentType type) {
        return TournamentOptionsCheck.problems(options, type, FREE_FOR_ALL);
    }

    private static void assertProblem(String problem, TournamentOptions options, TournamentType type) {
        Assert.assertEquals(Collections.singletonList(problem), problems(options, type));
    }

    @Test
    public void test_Playable() {
        Assert.assertEquals(Collections.emptyList(), problems(options(), new BoosterDraftEliminationTournamentType()));
        Assert.assertEquals(Collections.emptyList(), problems(options(), new SealedEliminationTournamentType()));
        Assert.assertEquals(Collections.emptyList(), problems(options(), new RandomBoosterDraftEliminationTournamentType()));
    }

    @Test
    public void test_UnknownTypes() {
        TournamentOptions options = options();
        options.setTournamentType("Something");
        assertProblem("Unknown tournament type Something", options, null);
        Assert.assertEquals(Collections.singletonList("Unknown game type Free For All"),
                TournamentOptionsCheck.problems(options, new SealedEliminationTournamentType(), null));
    }

    @Test
    public void test_Players() {
        TournamentOptions options = options();
        options.getPlayerTypes().remove(0);
        assertProblem("Tournament type Booster Draft Elimination needs 4 to 16 players, but has 3", options, new BoosterDraftEliminationTournamentType());
        Assert.assertEquals(Collections.emptyList(), problems(options, new SealedEliminationTournamentType()));

        // draft bots don't play the game
        options.getPlayerTypes().remove(0);
        options.getPlayerTypes().addAll(Collections.nCopies(6, PlayerType.COMPUTER_DRAFT_BOT));
        assertProblem("Game type Free For All needs 3 to 10 players, but has 2", options, new BoosterDraftEliminationTournamentType());
    }

    @Test
    public void test_DeckAndGameTypes() {
        TournamentOptions options = options();
        options.getMatchOptions().setDeckType("Constructed - Modern");
        assertProblem("Tournament type Sealed Elimination needs a limited deck type", options, new SealedEliminationTournamentType());
        options.getMatchOptions().setDeckType("Limited - Commander");
        assertProblem("Deck type Commander needs also a Commander game type", options, new SealedEliminationTournamentType());
    }

    @Test
    public void test_Sets() {
        TournamentOptions options = options();
        options.getLimitedOptions().getSetCodes().clear();
        assertProblem("No set is chosen", options, new BoosterDraftEliminationTournamentType());
        options.getLimitedOptions().getSetCodes().addAll(Arrays.asList("DOM", "???", "???"));
        assertProblem("Unknown set ???", options, new BoosterDraftEliminationTournamentType());
    }

    @Test
    public void test_Cubes() {
        TournamentOptions options = options();
        assertProblem("No cube is chosen", options, new BoosterDraftEliminationCubeTournamentType());
        options.getLimitedOptions().setDraftCubeName("Cube From Deck");
        assertProblem("The cube has no cards", options, new BoosterDraftEliminationCubeTournamentType());
        options.getLimitedOptions().setCubeFromDeck(new Deck());
        assertProblem("The cube has no cards", options, new BoosterDraftEliminationCubeTournamentType());
        options.setSavedTournament("its boosters are open already");
        Assert.assertEquals(Collections.emptyList(), problems(options, new BoosterDraftEliminationCubeTournamentType()));
    }

    @Test
    public void test_PickTime() {
        TournamentOptions options = options();
        TournamentType type = new BoosterDraftEliminationTournamentType();
        draftOptions(options).setTiming(DraftOptions.TimingOption.NONE);
        assertProblem("No pick time is chosen", options, type);
        draftOptions(options).setTiming(null);
        assertProblem("No pick time is chosen", options, type);
        draftOptions(options).setPickTimeout(0);
        Assert.assertEquals(Collections.emptyList(), problems(options, type));
        draftOptions(options).setPickTimeout(-1);
        assertProblem("The pick time can't be -1 seconds", options, type);

        LimitedOptions noDraft = new LimitedOptions();
        noDraft.getSetCodes().add("DOM");
        options.setLimitedOptions(noDraft);
        assertProblem("No pick time is chosen", options, type);
    }

    @Test
    public void test_NumberOfBoosters() {
        TournamentOptions options = options();
        LimitedOptions limitedOptions = options.getLimitedOptions();
        limitedOptions.getSetCodes().add("DOM");
        Assert.assertEquals("a booster of each set", 4, new BoosterDraftEliminationTournamentType().getNumBoosters(limitedOptions));
        Assert.assertEquals("default", 3, new BoosterDraftEliminationCubeTournamentType().getNumBoosters(limitedOptions));
        limitedOptions.setNumberBoosters(5);
        Assert.assertEquals(5, new BoosterDraftEliminationCubeTournamentType().getNumBoosters(limitedOptions));
        Assert.assertEquals(5, new RandomBoosterDraftEliminationTournamentType().getNumBoosters(limitedOptions));
        Assert.assertEquals("a booster of each set", 4, new SealedEliminationTournamentType().getNumBoosters(limitedOptions));
    }
}
