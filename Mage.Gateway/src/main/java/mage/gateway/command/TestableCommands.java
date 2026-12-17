package mage.gateway.command;

/**
 * {@link mage.remote.interfaces.Testable}: only whether the server runs in test mode; cheats are not exposed
 *
 * @author Alex Alvarez
 */
final class TestableCommands {

    private TestableCommands() {
    }

    static void register(CommandRegistry registry) {
        registry.register("isTestMode", (session, args) -> session.isTestMode());
    }
}
