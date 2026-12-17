package mage.gateway.command;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * The allowlist: each exposed method of XMage's client Session, registered by name with explicit argument decoding.
 * Nothing is called by reflection, so nothing is exposed by accident. Admin, cheat and connection-lifecycle methods
 * are not commands (sessions are opened and closed by the HTTP API itself).
 *
 * @author Alex Alvarez
 */
public final class CommandRegistry {

    private final Map<String, Command> commands = new TreeMap<>();

    /**
     * Every command the gateway offers
     */
    public static CommandRegistry standard() {
        CommandRegistry registry = new CommandRegistry();
        ChatCommands.register(registry);
        ClientDataCommands.register(registry);
        FeedbackCommands.register(registry);
        GamePlayCommands.register(registry);
        GameTypesCommands.register(registry);
        PlayerActionsCommands.register(registry);
        ReplaysCommands.register(registry);
        ServerStateCommands.register(registry);
        TestableCommands.register(registry);
        return registry;
    }

    public CommandRegistry register(String name, Command command) {
        if (commands.containsKey(name)) {
            throw new IllegalStateException("Command registered twice: " + name);
        }
        commands.put(name, command);
        return this;
    }

    /**
     * @return the command, or null if there is none by that name
     */
    public Command get(String name) {
        return commands.get(name);
    }

    public Set<String> names() {
        return Collections.unmodifiableSet(commands.keySet());
    }
}
