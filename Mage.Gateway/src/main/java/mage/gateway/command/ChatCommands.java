package mage.gateway.command;

/**
 * {@link mage.remote.interfaces.ChatSession}, without the admin broadcast
 *
 * @author Alex Alvarez
 */
final class ChatCommands {

    private ChatCommands() {
    }

    static void register(CommandRegistry registry) {
        registry.register("getRoomChatId", (session, args) -> session.getRoomChatId(args.uuid("roomId")));
        registry.register("getTableChatId", (session, args) -> session.getTableChatId(args.uuid("tableId")));
        registry.register("getGameChatId", (session, args) -> session.getGameChatId(args.uuid("gameId")));
        registry.register("getTournamentChatId", (session, args) -> session.getTournamentChatId(args.uuid("tournamentId")));
        registry.register("joinChat", (session, args) -> session.joinChat(args.uuid("chatId")));
        registry.register("leaveChat", (session, args) -> session.leaveChat(args.uuid("chatId")));
        registry.register("sendChatMessage", (session, args) -> session.sendChatMessage(args.uuid("chatId"), args.string("message")));
    }
}
