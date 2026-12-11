package mage.gateway.command;

/**
 * {@link mage.remote.interfaces.GameTypes}
 *
 * @author Alex Alvarez
 */
final class GameTypesCommands {

    private GameTypesCommands() {
    }

    static void register(CommandRegistry registry) {
        registry.register("getPlayerTypes", (session, args) -> session.getPlayerTypes());
        registry.register("getGameTypes", (session, args) -> session.getGameTypes());
        registry.register("getTournamentGameTypes", (session, args) -> session.getTournamentGameTypes());
        registry.register("getDeckTypes", (session, args) -> session.getDeckTypes());
        registry.register("getDraftCubes", (session, args) -> session.getDraftCubes());
        registry.register("getTournamentTypes", (session, args) -> session.getTournamentTypes());
    }
}
