package mage.players;

import mage.MageObject;
import mage.abilities.Ability;
import mage.abilities.ActivatedAbility;
import mage.abilities.Mode;
import mage.abilities.Modes;
import mage.cards.Card;
import mage.game.Game;
import mage.target.Target;
import mage.target.TargetAmount;

import java.io.Serializable;
import java.util.*;
import java.util.function.Supplier;

/**
 * The player decisions of one game, in the order they were made: with the game's starting state, enough to play
 * the game again (deterministic replay, see mage.util.GameRandom and mage.util.ObjectIds).
 * <p>
 * Each decision is a BEGIN entry, the ACTION entries the player carried out while deciding (activate an ability,
 * declare an attacker, add a target...), then an END entry with the result. Decisions made inside those actions
 * (targets of an activated ability, mana payment) are nested BEGIN..END blocks. A PLAYED_BY entry before a top-level
 * decision tells that from there on a person, or an AI, plays a player (see Game.changeController).
 * <p>
 * What is recorded follows a stack of frames on the game thread: a decision is recorded unless it is made inside
 * another decision (that is AI thinking, which a replay does not run), and an action is recorded when it is carried
 * out directly inside a decision.
 * <p>
 * Kept by the game itself, not its state: copies (saved states, AI simulations) neither record nor replay.
 */
public final class DecisionLog implements Serializable {

    public enum Kind {
        BEGIN, ACTION, END, PLAYED_BY
    }

    public static final class Entry implements Serializable {
        private final Kind kind;
        private final UUID playerId;
        private final String name;
        private final List<Serializable> values = new ArrayList<>();

        Entry(Kind kind, UUID playerId, String name) {
            this.kind = kind;
            this.playerId = playerId;
            this.name = name;
        }

        /**
         * An entry as it was recorded, read back from a saved timeline (see mage.game.timeline.TimelineRecord).
         */
        public static Entry of(Kind kind, UUID playerId, String name, List<? extends Serializable> values) {
            Entry entry = new Entry(kind, playerId, name);
            entry.values.addAll(values);
            return entry;
        }

        public Kind getKind() {
            return kind;
        }

        public UUID getPlayerId() {
            return playerId;
        }

        public String getName() {
            return name;
        }

        public Entry add(Serializable value) {
            values.add(value);
            return this;
        }

        public Serializable get(int index) {
            return values.get(index);
        }

        public int size() {
            return values.size();
        }

        public List<Serializable> getValues() {
            return Collections.unmodifiableList(values);
        }

        @Override
        public String toString() {
            return kind + " " + name + " " + (playerId == null ? "-" : playerId.toString().substring(0, 8)) + " " + values;
        }
    }

    /**
     * Thrown on replay when the game asks for something else than what was recorded.
     */
    public static final class ReplayMismatchException extends IllegalStateException {
        public ReplayMismatchException(String message) {
            super(message);
        }
    }

    private enum FrameType {
        DECISION, ACTION
    }

    private static final class Frame {
        final FrameType type;
        final UUID playerId;
        final Ability ability; // decision frames: the ability the decision is for, if any
        final Target target; // decision frames: the target the decision fills in, if any

        Frame(FrameType type, UUID playerId, Ability ability, Target target) {
            this.type = type;
            this.playerId = playerId;
            this.ability = ability;
            this.target = target;
        }
    }

    // where a target added inside a decision is, see locateTarget
    public static final String DECISION_TARGET = "decision target";
    public static final String UNKNOWN_TARGET = "unknown target";

    /**
     * Scope of a frame, closed by try-with-resources.
     */
    @FunctionalInterface
    public interface Scope extends AutoCloseable {
        @Override
        void close();
    }

    private static final Scope NO_SCOPE = () -> {
    };

    /**
     * Told about the top-level decisions of a log (decisions not made inside another one): see GameTimeline. All calls
     * come from the game thread.
     */
    public interface Listener {
        /**
         * A replay reached its live point: from here on the players decide.
         */
        void wentLive(DecisionLog log);

        /**
         * The first decision made live after a replay that stopped before the end of its line was not one already
         * recorded (see followedLine): the log now records into a new list, a copy of the line up to here, see line().
         * Called when that decision is complete, before afterTopLevelDecision.
         */
        void forked(DecisionLog log);

        /**
         * A decision made live after a replay that stopped before the end of its line, given as its entries made at
         * the line's index position: the line to follow on if a recorded line has the same decision there (the line
         * the log replayed, or another one that forked from it there), or null to record it as a new line (forked).
         * Called when that decision is complete; afterTopLevelDecision is not called for it.
         */
        List<Entry> followedLine(DecisionLog log, int position, List<Entry> decision);

        /**
         * A top-level decision is about to be recorded; its BEGIN entry will be at entryIndex.
         */
        void beforeTopLevelDecision(DecisionLog log, int entryIndex, UUID playerId, String method);

        /**
         * The top-level decision begun at entryIndex is recorded completely.
         */
        void afterTopLevelDecision(DecisionLog log, int entryIndex);
    }

    private boolean replaying;
    private List<Entry> entries;
    private int position; // next entry to replay
    private int liveFrom = Integer.MAX_VALUE; // replays until this entry, then records (see replayUntil)
    private boolean forkPending; // live, but the line still has the entries of the old future after position
    private List<Entry> oldLine; // recording the first decision after forkPending into a copy, see afterDecision
    private transient volatile UUID askedPlayerId; // see getAskedPlayerId
    private volatile boolean frozen; // records and replays nothing (a seek is on its way, see freeze)
    private int openTopLevel = -1; // recording: entry index of the open top-level decision's BEGIN
    private transient Listener listener;
    private transient Deque<Frame> frames = new ArrayDeque<>();

    private DecisionLog(boolean replaying, List<Entry> entries) {
        this.replaying = replaying;
        this.entries = entries;
    }

    public static DecisionLog record() {
        return new DecisionLog(false, new ArrayList<>());
    }

    /**
     * A log that feeds back the decisions of a recorded one.
     */
    public static DecisionLog replay(DecisionLog recorded) {
        return new DecisionLog(true, new ArrayList<>(recorded.entries));
    }

    /**
     * A log that replays the given line from an entry (where the game's state was restored) up to liveFrom, the
     * BEGIN of a top-level decision or the end of the line, then records. Recording goes on in the same list when
     * liveFrom is its end; otherwise into a copy of the line up to liveFrom (see Listener.forked), so the old future
     * stays as it was.
     */
    public static DecisionLog replayUntil(List<Entry> line, int from, int liveFrom, Listener listener) {
        if (from < 0 || from > liveFrom || liveFrom > line.size()) {
            throw new IllegalArgumentException("replay from " + from + " until " + liveFrom + " of " + line.size());
        }
        DecisionLog log = new DecisionLog(true, line);
        log.position = from;
        log.liveFrom = liveFrom;
        log.listener = listener;
        return log;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public boolean isReplaying() {
        return replaying;
    }

    public List<Entry> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    /**
     * The list this log replays or records into (shared with GameTimeline's branch).
     */
    public List<Entry> line() {
        return entries;
    }

    public int getPosition() {
        return position;
    }

    /**
     * Where the game is in the line: the next entry to replay, or the end of what was recorded.
     */
    public int currentIndex() {
        return replaying || forkPending ? position : entries.size();
    }

    /**
     * Stops recording and replaying, from any thread: a seek is on its way and the game thread is unwinding. Call
     * discardOpenDecision on the game thread afterwards.
     */
    public void freeze() {
        frozen = true;
    }

    /**
     * Game thread: the game ended. A decision still being made (a player conceded instead of making it) is not recorded:
     * going back to it asks again.
     */
    public void gameEnded() {
        if (!frames().isEmpty() && openTopLevel >= 0 && !replaying) {
            freeze();
        }
    }

    public boolean isFrozen() {
        return frozen;
    }

    /**
     * Game thread, after freeze: drops a top-level decision that was begun but not finished.
     */
    public void discardOpenDecision() {
        if (oldLine != null) {
            // the copy made for the open decision goes: back on the line it was replaying
            entries = oldLine;
            oldLine = null;
            forkPending = position < entries.size();
        } else if (openTopLevel >= 0 && !replaying && !forkPending) {
            entries.subList(openTopLevel, entries.size()).clear();
        }
        openTopLevel = -1;
    }

    /**
     * Called before every logged decision (see isLogged). At the top level: goes live at the live point, and tells
     * the listener about a decision to be recorded.
     */
    void beforeDecision(UUID playerId, String method) {
        if (!frames().isEmpty()) {
            return;
        }
        goLiveHere();
        if (replaying) {
            return;
        }
        if (forkPending) {
            // recorded into a copy: whether it forks is known once the decision is complete (afterDecision)
            oldLine = entries;
            entries = new ArrayList<>(entries.subList(0, position));
            forkPending = false;
        }
        openTopLevel = entries.size();
        if (listener != null) {
            listener.beforeTopLevelDecision(this, openTopLevel, playerId, method);
        }
    }

    /**
     * Ends a replay that reached its live point (see replayUntil): before the next decision, or when the game ended
     * without one. Returns whether the players decide now.
     */
    public boolean goLiveHere() {
        if (replaying && position >= liveFrom) {
            replaying = false;
            liveFrom = Integer.MAX_VALUE;
            forkPending = position < entries.size();
            if (listener != null) {
                listener.wentLive(this);
            }
        }
        return !replaying;
    }

    /**
     * Called after every logged decision: at the top level, tells the listener the decision is recorded.
     */
    void afterDecision() {
        if (!frames().isEmpty() || replaying || openTopLevel < 0 || frozen) {
            // frozen: the decision stays open, so discardOpenDecision drops it
            return;
        }
        int begun = openTopLevel;
        openTopLevel = -1;
        if (oldLine != null) {
            // the first decision after a replay that stopped early: the same as a recorded one follows that line on,
            // anything else starts a new one
            List<Entry> decision = new ArrayList<>(entries.subList(begun, entries.size()));
            List<Entry> next = listener != null ? listener.followedLine(this, position, decision)
                    : (sameDecision(oldLine, position, decision) ? oldLine : null);
            if (next != null) {
                entries = next;
                oldLine = null;
                position += decision.size();
                forkPending = position < entries.size();
                return;
            }
            oldLine = null;
            if (listener != null) {
                listener.forked(this);
            }
        }
        if (listener != null) {
            listener.afterTopLevelDecision(this, begun);
        }
    }

    /**
     * Whether line has the given decision (its entries, BEGIN to END) at index position: the same entries, values and
     * all, so the same decision with the same result.
     */
    public static boolean sameDecision(List<Entry> line, int position, List<Entry> decision) {
        if (position < 0 || position + decision.size() > line.size()) {
            return false;
        }
        for (int i = 0; i < decision.size(); i++) {
            Entry recorded = line.get(position + i);
            Entry made = decision.get(i);
            if (recorded.kind != made.kind || !Objects.equals(recorded.playerId, made.playerId)
                    || !Objects.equals(recorded.name, made.name) || !sameValue(recorded.values, made.values)) {
                return false;
            }
        }
        return true;
    }

    // values as recorded: lists and arrays (such as a target's description) compare element by element
    private static boolean sameValue(Object a, Object b) {
        if (a instanceof Object[] && b instanceof Object[]) {
            return sameValue(Arrays.asList((Object[]) a), Arrays.asList((Object[]) b));
        }
        if (a instanceof List && b instanceof List) {
            List<?> x = (List<?>) a;
            List<?> y = (List<?>) b;
            if (x.size() != y.size()) {
                return false;
            }
            for (int i = 0; i < x.size(); i++) {
                if (!sameValue(x.get(i), y.get(i))) {
                    return false;
                }
            }
            return true;
        }
        return Objects.equals(a, b);
    }

    /**
     * True when everything recorded was replayed.
     */
    public boolean isReplayComplete() {
        return position == entries.size();
    }

    private Deque<Frame> frames() {
        if (frames == null) {
            frames = new ArrayDeque<>();
        }
        return frames;
    }

    /**
     * True when a decision of the game's players is to be recorded or replayed here (not inside another decision).
     */
    public boolean isLogged() {
        Frame top = frames().peek();
        return top == null || top.type == FrameType.ACTION;
    }

    /**
     * No decision is being made, so the next one is a top-level one.
     */
    boolean isTopLevel() {
        return frames().isEmpty();
    }

    /**
     * The player who is making a decision, from any thread; null when none is.
     */
    public UUID getAskedPlayerId() {
        return askedPlayerId;
    }

    UUID currentDecisionPlayer() {
        Frame top = frames().peek();
        return top != null && top.type == FrameType.DECISION ? top.playerId : null;
    }

    // record

    Entry begin(UUID playerId, String method) {
        Entry entry = new Entry(Kind.BEGIN, playerId, method);
        if (!frozen) {
            entries.add(entry);
        }
        return entry;
    }

    /**
     * From the next decision on, a person or an AI plays the player.
     */
    void playedBy(UUID playerId, boolean human) {
        if (!frozen) {
            entries.add(new Entry(Kind.PLAYED_BY, playerId, "playedBy").add(human));
        }
    }

    Entry end(UUID playerId, String method) {
        Entry entry = new Entry(Kind.END, playerId, method);
        if (!frozen) {
            entries.add(entry);
        }
        return entry;
    }

    // the log of the decision being made on this thread, for actions that get no game (see playerAction)
    private static final ThreadLocal<DecisionLog> DECIDING = new ThreadLocal<>();
    private transient Game game; // the game this log belongs to, see attach

    /**
     * Called by the game that keeps this log.
     */
    public void attach(Game game) {
        this.game = game;
    }

    Scope enterDecision(UUID playerId, Ability ability, Target target) {
        frames().push(new Frame(FrameType.DECISION, playerId, ability, target));
        DecisionLog previous = DECIDING.get();
        DECIDING.set(this);
        UUID askedBefore = askedPlayerId;
        askedPlayerId = playerId;
        return () -> {
            askedPlayerId = askedBefore;
            frames().pop();
            if (previous == null) {
                DECIDING.remove();
            } else {
                DECIDING.set(previous);
            }
        };
    }

    /**
     * Call where a player carries out a decision (activate an ability, declare an attacker, add a target...), around
     * the whole action: records it if it is done directly inside a decision. The description is only computed then.
     */
    public static Scope action(Game game, UUID playerId, String name, Supplier<List<Serializable>> description) {
        DecisionLog log = game == null ? null : game.getDecisionLog();
        return log == null ? NO_SCOPE : log.actionHere(playerId, name, description);
    }

    /**
     * Same as action, for player methods that get no game (resetPassed): uses the log of the decision being made on
     * this thread, and only for the player object its game holds (not AI simulation players with the same id).
     */
    public static Scope playerAction(Player player, String name) {
        DecisionLog log = DECIDING.get();
        if (log == null || log.game == null) {
            return NO_SCOPE;
        }
        Player inGame = log.game.getPlayer(player.getId());
        if (inGame == null || (inGame != player && inGame.getRealPlayer() != player)) {
            return NO_SCOPE;
        }
        return log.actionHere(player.getId(), name, DecisionLog::values);
    }

    /**
     * Marks custom code run inside a decision that a replay can't run again (a test's runCode): close the scope
     * right away, before running the code, so engine actions it does are still recorded. A replay skips the mark,
     * and a log that has one is not expected to replay exactly.
     */
    public static Scope unscripted(Game game, UUID playerId, String description) {
        return action(game, playerId, UNSCRIPTED, () -> values(description));
    }

    public static final String UNSCRIPTED = "unscripted";

    /**
     * Whether the log has custom code that a replay can't run again (see unscripted).
     */
    public boolean hasUnscripted() {
        for (Entry entry : entries) {
            if (entry.getKind() == Kind.ACTION && UNSCRIPTED.equals(entry.getName())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Same as playerAction, for a player's mana pool (paying from the pool by hand: unlockManaType).
     */
    public static Scope poolAction(ManaPool pool, UUID playerId, String name, Supplier<List<Serializable>> description) {
        DecisionLog log = DECIDING.get();
        if (log == null || log.game == null) {
            return NO_SCOPE;
        }
        Player inGame = log.game.getPlayer(playerId);
        if (inGame == null || inGame.getManaPool() != pool) {
            return NO_SCOPE;
        }
        return log.actionHere(playerId, name, description);
    }

    private Scope actionHere(UUID playerId, String name, Supplier<List<Serializable>> description) {
        Frame top = frames().peek();
        if (top == null) {
            // done by the game, not in a decision (a trigger put on the stack): decisions made in it are top-level ones
            return NO_SCOPE;
        }
        if (!replaying && !frozen && top.type == FrameType.DECISION) {
            Entry entry = new Entry(Kind.ACTION, playerId != null ? playerId : top.playerId, name);
            for (Serializable value : description.get()) {
                entry.add(value);
            }
            entries.add(entry);
        }
        frames().push(new Frame(FrameType.ACTION, playerId, null, null));
        return () -> frames().pop();
    }

    /**
     * A target added: recorded with where the target is in the decision being made, so a replay adds it to the
     * same one: the decision's own target, [mode id, index] in the decision's ability, or unknown.
     */
    public static Scope targetAction(Game game, Target target, UUID id, Integer amount, boolean skipEvent, Ability source) {
        DecisionLog log = game == null ? null : game.getDecisionLog();
        if (log == null) {
            return NO_SCOPE;
        }
        return log.actionHere(null, "addTarget", () -> values(
                id, amount, skipEvent, source == null ? null : source.getId(), log.locateTarget(target),
                source == null ? null : source.getOriginalId()));
    }

    private Serializable locateTarget(Target target) {
        Frame top = frames().peek();
        if (top == null) {
            return UNKNOWN_TARGET;
        }
        if (top.target == target) {
            return DECISION_TARGET;
        }
        if (top.ability != null) {
            for (UUID modeId : top.ability.getModes().getSelectedModes()) {
                Mode mode = top.ability.getModes().get(modeId);
                if (mode == null) {
                    continue;
                }
                for (int i = 0; i < mode.getTargets().size(); i++) {
                    if (mode.getTargets().get(i) == target) {
                        return values(modeId, i).toArray(new Serializable[0]);
                    }
                }
            }
        }
        return UNKNOWN_TARGET;
    }

    // replay

    private Entry next(String what) {
        if (position >= entries.size()) {
            throw new ReplayMismatchException("replay: log ended, but the game asks for " + what);
        }
        return entries.get(position);
    }

    // a mismatch, with the log around it: what the recorded game did there
    private ReplayMismatchException mismatch(String message) {
        StringBuilder text = new StringBuilder(message).append("; log around it:");
        for (int i = Math.max(0, position - 12); i < Math.min(entries.size(), position + 4); i++) {
            text.append(i == position ? "\n  > " : "\n    ").append(i).append(' ').append(entries.get(i));
        }
        return new ReplayMismatchException(text.toString());
    }

    /**
     * The PLAYED_BY entry that comes next, or null when something else does.
     */
    Entry nextPlayedBy() {
        if (position < entries.size() && entries.get(position).kind == Kind.PLAYED_BY) {
            return entries.get(position++);
        }
        return null;
    }

    Entry expectBegin(UUID playerId, String method) {
        Entry entry = next("decision " + method);
        if (entry.kind != Kind.BEGIN || !entry.name.equals(method) || !entry.playerId.equals(playerId)) {
            throw mismatch("replay: game asks for decision " + method + " of "
                    + playerId.toString().substring(0, 8) + ", log has " + entry + " at " + position);
        }
        position++;
        return entry;
    }

    /**
     * The next recorded action of the open decision, or null when its END comes next.
     */
    Entry nextAction() {
        Entry entry = next("the end of a decision");
        if (entry.kind == Kind.ACTION) {
            position++;
            return entry;
        }
        return null;
    }

    Entry expectEnd(UUID playerId, String method) {
        Entry entry = next("end of " + method);
        if (entry.kind != Kind.END || !entry.name.equals(method) || !entry.playerId.equals(playerId)) {
            throw mismatch("replay: decision " + method + " ends, log has " + entry + " at " + position);
        }
        position++;
        return entry;
    }

    // describing game objects in entries

    /**
     * Ability, with what was chosen for it before it was handed over (modes, targets): AI players prepare those.
     */
    public static List<Serializable> describeAbility(Ability ability) {
        List<Serializable> values = new ArrayList<>();
        values.add(ability.getSourceId());
        values.add(ability.getId());
        Modes modes = ability.getModes();
        values.add(modes.isPreselected());
        ArrayList<Serializable> selected = new ArrayList<>();
        for (UUID modeId : modes.getSelectedModes()) {
            Mode mode = modes.get(modeId);
            if (mode == null) {
                selected.add("duplicate mode"); // a mode chosen twice: not supported yet
                continue;
            }
            ArrayList<Serializable> modeTargets = new ArrayList<>();
            modeTargets.add(modeId);
            for (Target target : mode.getTargets()) {
                modeTargets.add(describeTarget(target));
            }
            selected.add(modeTargets);
        }
        values.add(selected);
        // copies made with a new id (abilities gained from effects) keep the original one: found by it on replay
        values.add(ability.getOriginalId());
        return values;
    }

    public static List<Serializable> values(Serializable... values) {
        return new ArrayList<>(Arrays.asList(values));
    }

    /**
     * A spell cast directly: ability as in describeAbility (5 values), then noMana, then whether something allowed it
     * (not supported by replay yet).
     */
    public static List<Serializable> describeCast(Ability ability, boolean noMana, Object approvingObject) {
        List<Serializable> values = describeAbility(ability);
        values.add(noMana);
        values.add(approvingObject == null ? null : "approved by " + approvingObject);
        return values;
    }

    /**
     * Ids and amounts in a target, in order.
     */
    public static ArrayList<Serializable> describeTarget(Target target) {
        ArrayList<Serializable> values = new ArrayList<>();
        for (UUID id : target.getTargets()) {
            values.add(id);
            values.add(target.getTargetAmount(id));
        }
        // the player pressed done (a partial or empty selection): without it the game would ask again
        values.add(target.isSkipChoice());
        return values;
    }

    /**
     * Applies a description made by describeAbility to an ability found by its id.
     */
    @SuppressWarnings("unchecked")
    static void applyAbilityDescription(Ability ability, Entry entry, int offset, Game game) {
        Modes modes = ability.getModes();
        boolean preselected = (Boolean) entry.get(offset + 2);
        List<Serializable> selected = (List<Serializable>) entry.get(offset + 3);
        modes.clearSelectedModes();
        for (Serializable item : selected) {
            if (!(item instanceof List)) {
                throw new ReplayMismatchException("replay: unsupported recorded ability state: " + item);
            }
            List<Serializable> modeTargets = (List<Serializable>) item;
            UUID modeId = (UUID) modeTargets.get(0);
            modes.addSelectedMode(modeId);
            Mode mode = modes.get(modeId);
            for (int i = 1; i < modeTargets.size(); i++) {
                Target target = mode.getTargets().get(i - 1);
                applyTargetDescription(target, (List<Serializable>) modeTargets.get(i), ability, game);
            }
        }
        modes.setPreselected(preselected);
    }

    /**
     * Makes the target hold exactly the described ids and amounts, without events (setting up, not choosing).
     */
    static void applyTargetDescription(Target target, List<Serializable> description, Ability source, Game game) {
        // id and amount pairs, then whether the player pressed done
        int pairs = description.size() - description.size() % 2;
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < pairs; i += 2) {
            ids.add((UUID) description.get(i));
        }
        for (UUID id : new ArrayList<>(target.getTargets())) {
            if (!ids.contains(id)) {
                target.remove(id);
            }
        }
        if (pairs < description.size()) {
            target.setSkipChoice((Boolean) description.get(pairs));
        }
        for (int i = 0; i < pairs; i += 2) {
            UUID id = (UUID) description.get(i);
            int amount = (Integer) description.get(i + 1);
            if (target instanceof TargetAmount) {
                // keeps the remaining amount right; skipEvent: setting up, not choosing
                if (!target.getTargets().contains(id)) {
                    target.addTarget(id, amount, source, game, true);
                }
                continue;
            }
            if (!target.getTargets().contains(id)) {
                target.add(id, game);
            }
            if (target.getTargetAmount(id) != amount) {
                target.setTargetAmount(id, amount, game);
            }
        }
    }

    /**
     * Finds an ability the player handed over by its source and id: abilities of the source object, abilities given
     * to it by effects, special actions, then everything the player can play. By id, else by original id (a copy
     * made with a new id) among abilities of the same source.
     */
    static Ability findAbility(Game game, Player player, UUID sourceId, UUID abilityId, UUID originalId) {
        List<Ability> candidates = new ArrayList<>();
        MageObject object = sourceId == null ? null : game.getObject(sourceId);
        if (object != null) {
            candidates.addAll(object instanceof Card ? ((Card) object).getAbilities(game) : object.getAbilities());
        }
        if (sourceId != null && game.getState().getAllOtherAbilities(sourceId) != null) {
            candidates.addAll(game.getState().getAllOtherAbilities(sourceId));
        }
        // special actions, such as convoke or delve payments made while paying a cost
        candidates.addAll(game.getState().getSpecialActions());
        for (Ability ability : candidates) {
            if (ability.getId().equals(abilityId)) {
                return ability;
            }
        }
        List<ActivatedAbility> playable = player.getPlayable(game, true);
        for (Ability ability : playable) {
            if (ability.getId().equals(abilityId)) {
                return ability;
            }
        }
        if (originalId != null) {
            candidates.addAll(playable);
            for (Ability ability : candidates) {
                if (originalId.equals(ability.getOriginalId()) && Objects.equals(sourceId, ability.getSourceId())) {
                    return ability;
                }
            }
        }
        return null;
    }
}
