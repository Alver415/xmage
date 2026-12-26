package mage.game.tournament;

import mage.cards.ExpansionSet;
import mage.cards.Sets;
import mage.game.draft.DraftOptions;
import mage.game.match.MatchOptions;
import mage.game.match.MatchOptionsCheck;
import mage.game.match.MatchType;
import mage.players.PlayerType;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Whether a tournament can be played with its options, so a wrong one is refused with a reason before anybody joins it.
 * For the game itself see MatchOptionsCheck.
 *
 * @author alver415
 */
public final class TournamentOptionsCheck {

    private static final String CUBE_FROM_DECK = "Cube From Deck";
    private static final int PLAYERS_PER_MATCH = 2; // without the single game for everybody

    private TournamentOptionsCheck() {
    }

    /**
     * What is wrong with the options: nothing (an empty list) if the tournament can be played
     *
     * @param type     tournament type from the options, null if there is no such type
     * @param gameType game type from the match options, null if there is no such type
     */
    public static List<String> problems(TournamentOptions options, TournamentType type, MatchType gameType) {
        List<String> problems = new ArrayList<>();
        MatchOptions matchOptions = options.getMatchOptions();
        if (type == null) {
            problems.add("Unknown tournament type " + options.getTournamentType());
            return problems;
        }
        if (gameType == null) {
            problems.add("Unknown game type " + matchOptions.getGameType());
            return problems;
        }

        checkPlayers(options, type, gameType, problems);
        problems.addAll(MatchOptionsCheck.problems(matchOptions));
        if (options.isTimelineEnabled() && !matchOptions.isSingleGameTourney()) {
            problems.add("Only a tournament with a single game for all players can have a timeline");
        }
        if (type.isLimited()) {
            if (!MatchOptionsCheck.isLimited(matchOptions.getDeckType())) {
                problems.add("Tournament type " + type.getName() + " needs a limited deck type");
            }
            checkBoosters(options, type, problems);
        }
        if (type.isDraft()) {
            checkPickTime(options.getLimitedOptions(), problems);
        }
        return problems;
    }

    private static void checkPlayers(TournamentOptions options, TournamentType type, MatchType gameType, List<String> problems) {
        int players = options.getPlayerTypes().size();
        if (players < type.getMinPlayers() || players > type.getMaxPlayers()) {
            problems.add("Tournament type " + type.getName() + " needs " + type.getMinPlayers() + " to "
                    + type.getMaxPlayers() + " players, but has " + players);
        }
        // draft bots lose before the game
        int gamePlayers = options.getMatchOptions().isSingleGameTourney()
                ? (int) options.getPlayerTypes().stream().filter(PlayerType::isWorkablePlayer).count()
                : PLAYERS_PER_MATCH;
        if (gamePlayers < gameType.getMinPlayers() || gamePlayers > gameType.getMaxPlayers()) {
            problems.add("Game type " + gameType.getName() + " needs " + gameType.getMinPlayers() + " to "
                    + gameType.getMaxPlayers() + " players, but has " + gamePlayers);
        }
    }

    private static void checkBoosters(TournamentOptions options, TournamentType type, List<String> problems) {
        LimitedOptions limitedOptions = options.getLimitedOptions();
        if (type.isCubeBooster()) {
            String cube = limitedOptions.getDraftCubeName();
            if (cube == null || cube.isEmpty()) {
                problems.add("No cube is chosen");
            } else if (cube.startsWith(CUBE_FROM_DECK) && options.getSavedTournament() == null
                    && (limitedOptions.getCubeFromDeck() == null || limitedOptions.getCubeFromDeck().getCards().isEmpty())) {
                problems.add("The cube has no cards");
            }
            return;
        }
        if (type.isJumpstart()) {
            return;
        }
        if (limitedOptions.getSetCodes().isEmpty()) {
            problems.add("No set is chosen");
        }
        for (String code : new LinkedHashSet<>(limitedOptions.getSetCodes())) {
            ExpansionSet set = Sets.findSet(code);
            if (set == null) {
                problems.add("Unknown set " + code);
            } else if (!set.hasBoosters()) {
                problems.add("Set " + set.getName() + " has no boosters");
            }
        }
    }

    private static void checkPickTime(LimitedOptions limitedOptions, List<String> problems) {
        DraftOptions draftOptions = limitedOptions instanceof DraftOptions ? (DraftOptions) limitedOptions : null;
        if (draftOptions == null || draftOptions.getPickTimeout() == null
                && (draftOptions.getTiming() == null || draftOptions.getTiming() == DraftOptions.TimingOption.NONE)) {
            problems.add("No pick time is chosen");
        } else if (draftOptions.getPickTimeout() != null && draftOptions.getPickTimeout() < 0) {
            problems.add("The pick time can't be " + draftOptions.getPickTimeout() + " seconds");
        }
    }
}
