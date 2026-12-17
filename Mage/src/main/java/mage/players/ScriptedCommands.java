package mage.players;

import mage.game.Game;

/**
 * A player that changes the game by scripted commands outside the rules (test players: add counters and other
 * cheats). Such a command done inside a decision is recorded as a "scripted" action (see DecisionLog), and a replay
 * runs it again through this interface.
 */
public interface ScriptedCommands {

    /**
     * Runs a scripted command again, as recorded.
     *
     * @return false if the command can't be run here
     */
    boolean runScriptedCommand(String command, Game game);
}
