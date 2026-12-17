package mage.gateway.session;

/**
 * A reader asked for events the session's log no longer keeps
 *
 * @author Alex Alvarez
 */
public class EventsGoneException extends Exception {

    public EventsGoneException(long requested, long firstKept) {
        super("Events after " + requested + " are gone; the oldest kept is " + firstKept);
    }
}
