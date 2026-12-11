package mage.gateway.command;

/**
 * {@link mage.remote.interfaces.Feedback}
 *
 * @author Alex Alvarez
 */
final class FeedbackCommands {

    private FeedbackCommands() {
    }

    static void register(CommandRegistry registry) {
        registry.register("sendFeedback", (session, args) -> session.sendFeedback(
                args.string("title"), args.string("type"), args.string("message"), args.optionalString("email")));
    }
}
