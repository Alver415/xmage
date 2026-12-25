

package mage.server.game;

import mage.constants.RangeOfInfluence;
import mage.players.Player;
import mage.players.PlayerImpl;
import mage.players.PlayerType;
import org.apache.log4j.Logger;

import java.lang.reflect.Constructor;
import java.util.EnumMap;
import java.util.Optional;
import java.util.Set;

/**
 * @author BetaSteward_at_googlemail.com
 */
public enum PlayerFactory {

    instance;
    private static final Logger logger = Logger.getLogger(PlayerFactory.class);

    private final EnumMap<PlayerType, Class> playerTypes = new EnumMap<>(PlayerType.class);


    public Optional<Player> createPlayer(PlayerType playerType, String name, RangeOfInfluence range, int skill) {
        try {
            Class playerTypeClass = playerTypes.get(playerType);
            if (playerTypeClass != null) {
                Constructor<?> con = playerTypeClass.getConstructor(String.class, RangeOfInfluence.class, int.class);
                Player player = (Player) con.newInstance(name, range, skill);
                logger.trace("Player created: " + name + " - " + player.getId());
                return Optional.of(player);
            } else {
                logger.fatal("Unknown player type: " + playerType);
            }
        } catch (Exception ex) {
            logger.fatal("PlayerFactory error ", ex);
        }
        return Optional.empty();
    }

    /**
     * A player of another type who plays on for the given one: same id, name and state (see Game.changeController).
     *
     * @param player the player itself, not a wrapper of it
     */
    public Player convertPlayer(PlayerType playerType, Player player, int skill) {
        try {
            Class<?> playerTypeClass = playerTypes.get(playerType);
            return (Player) playerTypeClass.getConstructor(PlayerImpl.class, int.class).newInstance(player, skill);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Can't make a player of type " + playerType, e);
        }
    }

    public Set<PlayerType> getPlayerTypes() {
        return playerTypes.keySet();
    }

    public void addPlayerType(String name, Class playerType) {
        // will raise error and stop on unknown player and that's ok - it's require HumanPlayer anyway
        PlayerType type = PlayerType.getByDescription(name);
        if (playerType != null) {
            this.playerTypes.put(type, playerType);
        }
    }
}
