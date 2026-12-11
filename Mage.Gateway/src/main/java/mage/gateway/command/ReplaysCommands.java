package mage.gateway.command;

/**
 * {@link mage.remote.interfaces.Replays}
 *
 * @author Alex Alvarez
 */
final class ReplaysCommands {

    private ReplaysCommands() {
    }

    static void register(CommandRegistry registry) {
        registry.register("replayGame", (session, args) -> session.replayGame(args.uuid("gameId")));
        registry.register("startReplay", (session, args) -> session.startReplay(args.uuid("gameId")));
        registry.register("stopReplay", (session, args) -> session.stopReplay(args.uuid("gameId")));
        registry.register("nextPlay", (session, args) -> session.nextPlay(args.uuid("gameId")));
        registry.register("previousPlay", (session, args) -> session.previousPlay(args.uuid("gameId")));
        registry.register("skipForward", (session, args) -> session.skipForward(args.uuid("gameId"), args.integer("moves")));
    }
}
