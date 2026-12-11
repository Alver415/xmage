package mage.gateway.command;

import mage.players.net.UserData;

/**
 * {@link mage.remote.interfaces.ClientData}, without the client-side JSON log switches
 *
 * @author Alex Alvarez
 */
final class ClientDataCommands {

    private ClientDataCommands() {
    }

    static void register(CommandRegistry registry) {
        registry.register("getUserName", (session, args) -> session.getUserName());
        // fields left out keep UserData.getDefaultUserDataView()
        registry.register("updatePreferencesForServer", (session, args) -> session.updatePreferencesForServer(args.object("userData", UserData.class)));
    }
}
