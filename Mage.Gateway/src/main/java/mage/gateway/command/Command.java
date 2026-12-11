package mage.gateway.command;

import mage.remote.Session;

/**
 * One allowlisted method of XMage's client {@link Session}: decodes its arguments and calls it
 *
 * @author Alex Alvarez
 */
@FunctionalInterface
public interface Command {

    /**
     * @return the method's result, or null for a void method
     * @throws IllegalArgumentException for missing or malformed arguments
     */
    Object execute(Session session, Arguments arguments) throws Exception;
}
