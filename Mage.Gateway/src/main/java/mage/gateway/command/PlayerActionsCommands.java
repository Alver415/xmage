package mage.gateway.command;

import mage.cards.decks.DeckCardLists;
import mage.game.match.MatchOptions;
import mage.game.tournament.TournamentOptions;
import mage.players.PlayerType;

/**
 * {@link mage.remote.interfaces.PlayerActions}
 *
 * @author Alex Alvarez
 */
final class PlayerActionsCommands {

    private PlayerActionsCommands() {
    }

    static void register(CommandRegistry registry) {
        registry.register("createTable", (session, args) -> session.createTable(args.uuid("roomId"), matchOptions(args)));
        registry.register("createTournamentTable", (session, args) -> session.createTournamentTable(
                args.uuid("roomId"), tournamentOptions(args)));
        // two Session overloads: with the room, or by table only
        registry.register("removeTable", (session, args) -> args.has("roomId")
                ? session.removeTable(args.uuid("roomId"), args.uuid("tableId"))
                : session.removeTable(args.uuid("tableId")));
        registry.register("joinGame", (session, args) -> session.joinGame(args.uuid("gameId")));
        registry.register("joinDraft", (session, args) -> session.joinDraft(args.uuid("draftId")));
        registry.register("joinTournament", (session, args) -> session.joinTournament(args.uuid("tournamentId")));
        registry.register("leaveTable", (session, args) -> session.leaveTable(args.uuid("roomId"), args.uuid("tableId")));
        registry.register("swapSeats", (session, args) -> session.swapSeats(
                args.uuid("roomId"), args.uuid("tableId"), args.integer("seatNum1"), args.integer("seatNum2")));
        registry.register("startTournament", (session, args) -> session.startTournament(args.uuid("roomId"), args.uuid("tableId")));
        registry.register("joinTournamentTable", (session, args) -> session.joinTournamentTable(
                args.uuid("roomId"), args.uuid("tableId"), args.string("playerName"),
                args.enumValue("playerType", PlayerType.class), args.integer("skill", 1),
                args.optionalObject("deckList", DeckCardLists.class), args.optionalString("password")));
        registry.register("watchTable", (session, args) -> session.watchTable(args.uuid("roomId"), args.uuid("tableId")));
        registry.register("watchTournamentTable", (session, args) -> session.watchTournamentTable(args.uuid("tableId")));
        registry.register("joinTable", (session, args) -> session.joinTable(
                args.uuid("roomId"), args.uuid("tableId"), args.string("playerName"),
                args.enumValue("playerType", PlayerType.class), args.integer("skill", 1),
                args.optionalObject("deckList", DeckCardLists.class), args.optionalString("password")));
        registry.register("getTable", (session, args) -> session.getTable(args.uuid("roomId"), args.uuid("tableId")));
        registry.register("getTournament", (session, args) -> session.getTournament(args.uuid("tournamentId")));
        registry.register("isTableOwner", (session, args) -> session.isTableOwner(args.uuid("roomId"), args.uuid("tableId")));
    }

    /**
     * MatchOptions field by field; left-out fields keep XMage's defaults, and the fields a table can't do without are
     * required
     */
    static MatchOptions matchOptions(Arguments args) {
        MatchOptions options = args.object("matchOptions", MatchOptions.class);
        require(options.getName(), "matchOptions.name");
        require(options.getGameType(), "matchOptions.gameType");
        require(options.getDeckType(), "matchOptions.deckType");
        if (options.getPlayerTypes() == null || options.getPlayerTypes().isEmpty() || options.getPlayerTypes().contains(null)) {
            throw new IllegalArgumentException("Argument 'matchOptions.playerTypes' must list a player type per seat");
        }
        if (options.getWinsNeeded() < 1) {
            throw new IllegalArgumentException("Argument 'matchOptions.winsNeeded' must be at least 1");
        }
        return options;
    }

    static TournamentOptions tournamentOptions(Arguments args) {
        TournamentOptions options = args.object("tournamentOptions", TournamentOptions.class);
        require(options.getName(), "tournamentOptions.name");
        require(options.getTournamentType(), "tournamentOptions.tournamentType");
        if (options.getMatchOptions() == null) {
            throw new IllegalArgumentException("Missing argument 'tournamentOptions.matchOptions'");
        }
        return options;
    }

    private static void require(String value, String name) {
        if (value == null || value.isEmpty()) {
            throw new IllegalArgumentException("Missing argument '" + name + "'");
        }
    }
}
