package mage.gateway.command;

/**
 * {@link mage.remote.interfaces.ServerState}
 *
 * @author Alex Alvarez
 */
final class ServerStateCommands {

    private ServerStateCommands() {
    }

    static void register(CommandRegistry registry) {
        registry.register("getMainRoomId", (session, args) -> session.getMainRoomId());
        registry.register("getUsers", (session, args) -> session.getUsers());
        registry.register("getRoomUsers", (session, args) -> session.getRoomUsers(args.uuid("roomId")));
        registry.register("getServerMessages", (session, args) -> session.getServerMessages());
        registry.register("getTables", (session, args) -> session.getTables(args.uuid("roomId")));
        registry.register("getFinishedMatches", (session, args) -> session.getFinishedMatches(args.uuid("roomId")));
        registry.register("getVersionInfo", (session, args) -> session.getVersionInfo());
        registry.register("isServerReady", (session, args) -> session.isServerReady());
    }
}
