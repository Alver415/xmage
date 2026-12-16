package mage.game;

import mage.abilities.Ability;
import mage.counters.Counter;
import mage.counters.Counters;
import mage.game.command.CommandObject;
import mage.game.permanent.Permanent;
import mage.game.stack.StackObject;
import mage.players.Player;
import mage.target.Target;

import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Readable description of the rules-relevant game state, for determinism checks: two runs of the same game
 * (same seed, same decisions) must give the same fingerprint at every point, and the first difference shows
 * where they went apart.
 * <p>
 * Keeps the order of zones and collections on purpose: iteration order is part of what must be deterministic
 * (it decides trigger order, effect order, "first" choices). Leaves out cosmetic data (images, logs, timers).
 */
public final class GameFingerprint {

    private GameFingerprint() {
    }

    public static String of(Game game) {
        GameState state = game.getState();
        StringBuilder sb = new StringBuilder();
        sb.append("turn ").append(game.getTurnNum())
                .append(" step ").append(game.getTurnStepType())
                .append(" active ").append(shortId(game.getActivePlayerId()))
                .append(" priority ").append(shortId(game.getPriorityPlayerId()))
                .append(" ids ").append(state.getIdGenerator().getCount())
                .append(" random ").append(Long.toHexString(state.getRandom().getPosition()))
                .append('\n');

        for (Player player : state.getPlayers().values()) {
            sb.append("player ").append(shortId(player.getId()))
                    .append(" life ").append(player.getLife())
                    .append(player.hasLost() ? " lost" : "")
                    .append(player.hasWon() ? " won" : "")
                    .append(player.hasLeft() ? " left" : "")
                    .append(" lands ").append(player.getLandsPlayed())
                    .append(" counters ").append(counters(player.getCountersAsCopy()))
                    .append(" pool ").append(player.getManaPool().getMana())
                    .append('\n');
            sb.append("  hand ").append(ids(player.getHand())).append('\n');
            sb.append("  library ").append(ids(player.getLibrary().getCardList())).append('\n');
            sb.append("  graveyard ").append(ids(player.getGraveyard())).append('\n');
        }

        for (Permanent permanent : game.getBattlefield().getAllPermanents()) {
            sb.append("permanent ").append(shortId(permanent.getId()))
                    .append(' ').append(permanent.getName())
                    .append(" ctrl ").append(shortId(permanent.getControllerId()))
                    .append(permanent.isTapped() ? " tapped" : "")
                    .append(permanent.isPhasedIn() ? "" : " phased-out")
                    .append(permanent.isFaceDown(game) ? " face-down" : "")
                    .append(" pt ").append(permanent.getPower().getValue()).append('/').append(permanent.getToughness().getValue())
                    .append(" dmg ").append(permanent.getDamage())
                    .append(" counters ").append(counters(permanent.getCounters(game)))
                    .append(" attached ").append(ids(permanent.getAttachments()))
                    .append(" abilities ").append(permanent.getAbilities(game).size())
                    .append('\n');
        }

        for (StackObject stackObject : state.getStack()) {
            sb.append("stack ").append(shortId(stackObject.getId()))
                    .append(' ').append(stackObject.getName())
                    .append(" ctrl ").append(shortId(stackObject.getControllerId()));
            Ability ability = stackObject.getStackAbility();
            if (ability != null) {
                for (Target target : ability.getAllSelectedTargets()) {
                    sb.append(" targets ").append(ids(target.getTargets()));
                }
            }
            sb.append('\n');
        }

        for (ExileZone zone : state.getExile().getExileZones()) {
            if (!zone.isEmpty()) {
                sb.append("exile ").append(shortId(zone.getId())).append(' ').append(ids(zone)).append('\n');
            }
        }

        for (CommandObject commandObject : state.getCommand()) {
            sb.append("command ").append(shortId(commandObject.getId())).append(' ').append(commandObject.getName()).append('\n');
        }

        sb.append("effects ").append(state.getContinuousEffects().getTotalEffectsCount())
                .append(" triggers waiting ").append(state.getPlayers().keySet().stream().mapToInt(id -> state.getTriggered(id).size()).sum())
                .append('\n');
        return sb.toString();
    }

    private static String counters(Counters counters) {
        if (counters == null || counters.isEmpty()) {
            return "-";
        }
        // HashMap by name: sort, so only the counters themselves matter
        Map<String, Integer> sorted = new TreeMap<>();
        for (Counter counter : counters.values()) {
            sorted.put(counter.getName(), counter.getCount());
        }
        return sorted.toString();
    }

    private static String ids(Collection<UUID> ids) {
        return ids.stream().map(GameFingerprint::shortId).collect(Collectors.joining(",", "[", "]"));
    }

    private static String shortId(UUID id) {
        return id == null ? "-" : id.toString().substring(0, 8);
    }
}
