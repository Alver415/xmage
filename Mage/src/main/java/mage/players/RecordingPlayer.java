package mage.players;

import mage.abilities.Ability;
import mage.abilities.ActivatedAbility;
import mage.abilities.SpellAbility;
import mage.cards.Card;
import mage.choices.Choice;
import mage.game.Game;
import mage.target.Target;
import mage.util.ObjectIds;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * Wraps a player of a game to separate its decisions from the rules, for deterministic replay.
 * <p>
 * Decision methods (priority, choose..., playMana, selectAttackers...) run with the game's ids suspended: whatever
 * a player (AI search, scoring, UI checks) makes while deciding must not use up the game's ids, because a replay
 * feeds the recorded decisions back without running that code. Applying a decision (activating an ability,
 * declaring an attacker, adding a target...) switches back to the game's ids (see ObjectIds.useGame), since a
 * replay applies decisions the same way.
 * <p>
 * When the game has a DecisionLog, decisions are recorded to it, or on replay taken from it: the wrapped player is
 * then not asked at all, the recorded actions are carried out and the recorded result returned.
 * <p>
 * As the game knows its players only by their wrappers, the wrapped player can be replaced by one that decides
 * differently (a person instead of an AI, see Game.changeController).
 * <p>
 * Everything else is delegated unchanged. Most of this class is generated from the Player interface: when the
 * interface changes, add the new methods the same way (decisions through decide/decideValue).
 */
public class RecordingPlayer implements Player {

    private Player delegate;
    private boolean decidedByHuman; // the wrapped player's kind; its isHuman is the game's state, see recordWhoPlays

    /**
     * The wrapped player, or the player itself if it isn't wrapped.
     */
    public static Player unwrap(Player player) {
        return player instanceof RecordingPlayer ? ((RecordingPlayer) player).delegate : player;
    }

    public RecordingPlayer(Player delegate) {
        if (delegate instanceof RecordingPlayer) {
            throw new IllegalArgumentException("Player is already wrapped: " + delegate.getName());
        }
        this.delegate = delegate;
        this.decidedByHuman = delegate.isHuman();
    }

    /**
     * Game thread, while no code of the wrapped player runs: replaces it (see Game.changeController).
     *
     * @param newController makes the new player from the one until now: same id, name and state
     */
    public void changeController(UnaryOperator<Player> newController) {
        Player old = delegate.getRealPlayer();
        Player changed = newController.apply(old);
        if (changed instanceof RecordingPlayer || !changed.getId().equals(old.getId())) {
            throw new IllegalArgumentException("Wrong code usage: a new controller must be the same player, not " + changed);
        }
        decidedByHuman = changed.isHuman();
        changed.setHuman(old.isHuman()); // until the game's next decision, see recordWhoPlays
        changed.abortReset(); // the old one may have been stopped to replace it
        if (changed.getMatchPlayer() != null) {
            changed.getMatchPlayer().setPlayer(changed);
        }
        delegate = changed;
    }

    /**
     * Before a decision is recorded: the players whose controller is of another kind (person or AI) than the game's
     * state says change now, and the log keeps it. So it holds after a controller changed, after going back to before
     * that, and in a saved game loaded with other players.
     */
    private static void recordWhoPlays(DecisionLog log, Game game) {
        for (Player player : game.getPlayers().values()) {
            if (player instanceof RecordingPlayer && player.isHuman() != ((RecordingPlayer) player).decidedByHuman) {
                boolean human = ((RecordingPlayer) player).decidedByHuman;
                log.playedBy(player.getId(), human);
                playedBy(player, human, game);
            }
        }
    }

    private static void replayWhoPlays(DecisionLog log, Game game) {
        DecisionLog.Entry entry;
        while ((entry = log.nextPlayedBy()) != null) {
            playedBy(game.getPlayer(entry.getPlayerId()), (Boolean) entry.get(0), game);
        }
    }

    private static void playedBy(Player player, boolean human, Game game) {
        player.setHuman(human);
        if (!human) {
            // an AI can't control another player's turn (see PlayerImpl.controlPlayersTurn): they get it back
            for (UUID controlledId : new ArrayList<>(player.getPlayersUnderYourControl())) {
                game.getPlayer(controlledId).setGameUnderYourControl(game, true);
            }
        }
    }

    public Player getDelegate() {
        return delegate;
    }

    @Override
    public RecordingPlayer copy() {
        RecordingPlayer copy = new RecordingPlayer(delegate.copy());
        copy.decidedByHuman = decidedByHuman;
        return copy;
    }

    @Override
    public Player getRealPlayer() {
        return delegate.getRealPlayer();
    }

    @Override
    public void restore(Player player) {
        delegate.restore(player instanceof RecordingPlayer ? ((RecordingPlayer) player).delegate : player);
    }

    @Override
    public void restoreResult(Player player) {
        delegate.restoreResult(player instanceof RecordingPlayer ? ((RecordingPlayer) player).delegate : player);
    }

    @Override
    public String toString() {
        return delegate.toString();
    }

    // decisions

    private <T> T decideValue(Game game, String method, Target target, Choice choice, Ability source, Supplier<T> call) {
        return decide(game, method, target, choice, source, call, value -> (Serializable) value, value -> {
            @SuppressWarnings("unchecked")
            T result = (T) value;
            return result;
        });
    }

    /**
     * A decision of this player: made by the wrapped player and recorded, or taken from the game's log on replay.
     *
     * @param target  the target the decision fills in, if any
     * @param choice  the choice the decision fills in, if any
     * @param source  the ability the decision is for, if any
     * @param toLog   the result as it is written to the log
     * @param fromLog the result as read back from the log
     */
    private <T> T decide(Game game, String method, Target target, Choice choice, Ability source, Supplier<T> call,
                         Function<T, Serializable> toLog, Function<Serializable, T> fromLog) {
        DecisionLog log = game == null ? null : game.getDecisionLog();
        if (log == null || log.isFrozen() || !log.isLogged()) {
            // no log, inside another decision (AI thinking), or a seek is on its way (the game is unwinding):
            // just keep the game's ids out of it
            try (ObjectIds.Scope ignored = ObjectIds.suspend()) {
                return call.get();
            }
        }
        log.beforeDecision(getId(), method);
        if (log.isReplaying()) {
            replayWhoPlays(log, game);
            log.expectBegin(getId(), method);
            try (DecisionLog.Scope ignored = log.enterDecision(getId(), source, target)) {
                DecisionLog.Entry action;
                while ((action = log.nextAction()) != null) {
                    replayAction(action, game, target, source);
                }
            }
            DecisionLog.Entry end = log.expectEnd(getId(), method);
            readFilledIn(end, target, choice, source, game);
            return fromLog.apply(end.get(0));
        }
        if (log.isTopLevel()) {
            recordWhoPlays(log, game);
        }
        log.begin(getId(), method);
        T result;
        try (DecisionLog.Scope ignored = log.enterDecision(getId(), source, target);
             ObjectIds.Scope suspended = ObjectIds.suspend()) {
            game.applyControllerChange(getId());
            do {
                result = call.get();
            } while (game.applyControllerChange(getId())); // replaced while being asked: ask the new one
        }
        DecisionLog.Entry end = log.end(getId(), method);
        end.add(toLog.apply(result));
        writeFilledIn(end, target, choice);
        log.afterDecision();
        return result;
    }

    private static void writeFilledIn(DecisionLog.Entry end, Target target, Choice choice) {
        if (target != null) {
            end.add(DecisionLog.describeTarget(target));
        }
        if (choice != null) {
            end.add(choice.getChoiceKey());
            end.add(choice.getChoice());
            end.add(choice.isChosenSpecial());
        }
    }

    @SuppressWarnings("unchecked")
    private static void readFilledIn(DecisionLog.Entry end, Target target, Choice choice, Ability source, Game game) {
        int next = 1;
        if (target != null) {
            DecisionLog.applyTargetDescription(target, (List<Serializable>) end.get(next++), source, game);
        }
        if (choice != null) {
            String key = (String) end.get(next++);
            String value = (String) end.get(next++);
            boolean special = (Boolean) end.get(next);
            if (key != null) {
                choice.setChoiceByKey(key, special);
            } else if (value != null) {
                choice.setChoice(value, special);
            }
        }
    }

    /**
     * Carries out an action recorded inside a decision, the way the player did.
     */
    private void replayAction(DecisionLog.Entry action, Game game, Target decisionTarget, Ability decisionSource) {
        switch (action.getName()) {
            case "activate": {
                ActivatedAbility ability = (ActivatedAbility) findRecordedAbility(action, game);
                delegate.activateAbility(ability, game);
                return;
            }
            case "cast": {
                SpellAbility ability = (SpellAbility) findRecordedAbility(action, game);
                if (action.get(6) != null) {
                    throw new DecisionLog.ReplayMismatchException("replay: cast " + action.get(6) + " is not supported yet");
                }
                delegate.cast(ability, game, (Boolean) action.get(5), null);
                return;
            }
            case "playLand":
                delegate.playLand(game.getCard((UUID) action.get(0)), game, (Boolean) action.get(1));
                return;
            case "attack":
                delegate.declareAttacker((UUID) action.get(0), (UUID) action.get(1), game, (Boolean) action.get(2));
                return;
            case "block":
                delegate.declareBlocker((UUID) action.get(0), (UUID) action.get(1), (UUID) action.get(2), game, (Boolean) action.get(3));
                return;
            case "removeAttacker":
                game.getCombat().removeAttacker((UUID) action.get(0), game);
                return;
            case "removeBlocker":
                game.getCombat().removeBlocker((UUID) action.get(0), (UUID) action.get(1), game);
                return;
            case "pass":
                actingPlayer(action, game).pass(game);
                return;
            case "resetPassed":
                actingPlayer(action, game).resetPassed();
                return;
            case "bookmark": {
                int bookmark;
                try (ObjectIds.Scope ignored = idScope((Boolean) action.get(1), game)) {
                    bookmark = game.bookmarkState();
                }
                if (bookmark != (Integer) action.get(0)) {
                    throw new DecisionLog.ReplayMismatchException("replay: bookmark " + bookmark + " instead of " + action);
                }
                return;
            }
            case "restore":
                try (ObjectIds.Scope ignored = idScope((Boolean) action.get(2), game)) {
                    if ((Boolean) action.get(1)) {
                        game.restoreStateKeepingStack((Integer) action.get(0), "replay");
                    } else {
                        game.restoreState((Integer) action.get(0), "replay");
                    }
                }
                return;
            case "removeBookmark":
                game.removeBookmark((Integer) action.get(0));
                return;
            case "scripted": {
                Player player = actingPlayer(action, game);
                if (!(player instanceof ScriptedCommands)
                        || !((ScriptedCommands) player).runScriptedCommand((String) action.get(0), game)) {
                    throw new DecisionLog.ReplayMismatchException("replay: can't run scripted command " + action);
                }
                return;
            }
            case "unscripted":
                // custom code of a test (not replayable): the replay goes on without it, see DecisionLog.unscripted
                return;
            case "setStock":
                actingPlayer(action, game).getManaPool().setStock();
                return;
            case "unlockManaType":
                actingPlayer(action, game).getManaPool().unlockManaType((mage.constants.ManaType) action.get(0));
                return;
            case "addTarget": {
                Target target = recordedTarget(action, decisionTarget, decisionSource);
                UUID sourceId = (UUID) action.get(3);
                Ability source;
                if (sourceId == null) {
                    source = null;
                } else if (decisionSource != null && (decisionSource.getId().equals(sourceId)
                        || decisionSource.getOriginalId().equals(action.get(5)))) {
                    source = decisionSource;
                } else {
                    throw new DecisionLog.ReplayMismatchException("replay: target added for another ability: " + action
                            + (decisionSource == null ? ", decision has no ability"
                            : ", decision is for " + decisionSource.getId() + " / " + decisionSource.getOriginalId()));
                }
                UUID id = (UUID) action.get(0);
                Integer amount = (Integer) action.get(1);
                boolean skipEvent = (Boolean) action.get(2);
                if (amount == null) {
                    target.addTarget(id, source, game, skipEvent);
                } else {
                    target.addTarget(id, amount, source, game, skipEvent);
                }
                return;
            }
            default:
                throw new DecisionLog.ReplayMismatchException("replay: action not supported yet: " + action);
        }
    }

    /**
     * Ids as they were when an action was recorded: the game's, or suspended (inside AI thinking).
     */
    private static ObjectIds.Scope idScope(boolean gameIdsWereActive, Game game) {
        return gameIdsWereActive ? ObjectIds.useGame(game) : ObjectIds.suspend();
    }

    /**
     * The target an addTarget entry was recorded for, see DecisionLog.targetAction.
     */
    private static Target recordedTarget(DecisionLog.Entry action, Target decisionTarget, Ability decisionSource) {
        Serializable where = action.get(4);
        if (DecisionLog.DECISION_TARGET.equals(where) && decisionTarget != null) {
            return decisionTarget;
        }
        if (where instanceof Serializable[] && decisionSource != null) {
            Serializable[] location = (Serializable[]) where;
            mage.abilities.Mode mode = decisionSource.getModes().get((UUID) location[0]);
            int index = (Integer) location[1];
            if (mode != null && index < mode.getTargets().size()) {
                return mode.getTargets().get(index);
            }
        }
        throw new DecisionLog.ReplayMismatchException("replay: can't find the target of " + action);
    }

    /**
     * The player an action was recorded for: a decision may act on other players (AI resets everyone's passes).
     */
    private Player actingPlayer(DecisionLog.Entry action, Game game) {
        if (action.getPlayerId().equals(getId())) {
            return delegate;
        }
        Player player = game.getPlayer(action.getPlayerId());
        if (player == null) {
            throw new DecisionLog.ReplayMismatchException("replay: unknown player in " + action);
        }
        return unwrap(player);
    }

    /**
     * The ability of an activate or cast entry, as the player handed it over (a copy with the recorded modes and
     * targets).
     */
    private Ability findRecordedAbility(DecisionLog.Entry action, Game game) {
        UUID sourceId = (UUID) action.get(0);
        UUID abilityId = (UUID) action.get(1);
        Ability found = DecisionLog.findAbility(game, delegate, sourceId, abilityId, (UUID) action.get(4));
        if (found == null) {
            throw new DecisionLog.ReplayMismatchException("replay: ability not found: " + action);
        }
        Ability ability = found.copy();
        DecisionLog.applyAbilityDescription(ability, action, 0, game);
        return ability;
    }

    private static Serializable describeChosenAbility(Ability ability) {
        return ability == null ? null : DecisionLog.values(ability.getSourceId(), ability.getId(), ability.getOriginalId()).toArray(new Serializable[0]);
    }

    private Ability findChosenAbility(Game game, Card card, Serializable value) {
        if (value == null) {
            return null;
        }
        Serializable[] ids = (Serializable[]) value;
        UUID abilityId = (UUID) ids[1];
        for (Ability ability : card.getAbilities(game)) {
            if (ability.getId().equals(abilityId)) {
                return ability;
            }
        }
        Ability found = DecisionLog.findAbility(game, delegate, (UUID) ids[0], abilityId, (UUID) ids[2]);
        if (found == null) {
            throw new DecisionLog.ReplayMismatchException("replay: chosen ability not found: " + Arrays.toString(ids));
        }
        return found;
    }

    private static Serializable describeList(List<Integer> list) {
        return list == null ? null : new ArrayList<>(list);
    }

    @SuppressWarnings("unchecked")
    private static List<Integer> readList(Serializable value) {
        return value == null ? null : new ArrayList<>((List<Integer>) value);
    }

    @Override
    public void abort() {
        delegate.abort();
    }

    @Override
    public void abortReset() {
        delegate.abortReset();
    }

    @Override
    public boolean activateAbility(mage.abilities.ActivatedAbility p0, mage.game.Game p1) {
        return delegate.activateAbility(p0, p1);
    }

    @Override
    public void addAbility(mage.abilities.Ability p0) {
        delegate.addAbility(p0);
    }

    @Override
    public boolean addAttachment(java.util.UUID p0, mage.abilities.Ability p1, mage.game.Game p2) {
        return delegate.addAttachment(p0, p1, p2);
    }

    @Override
    public void addAvailableTriggeredMana(java.util.List<mage.Mana> p0) {
        delegate.addAvailableTriggeredMana(p0);
    }

    @Override
    public void addCommanderId(java.util.UUID p0) {
        delegate.addCommanderId(p0);
    }

    @Override
    public boolean addCounters(mage.counters.Counter p0, java.util.UUID p1, mage.abilities.Ability p2, mage.game.Game p3) {
        return delegate.addCounters(p0, p1, p2, p3);
    }

    @Override
    public void addDesignation(mage.designations.Designation p0) {
        delegate.addDesignation(p0);
    }

    @Override
    public void addPayLifeCostRestriction(mage.players.Player.PayLifeCostRestriction p0) {
        delegate.addPayLifeCostRestriction(p0);
    }

    @Override
    public void addPermissionToShowHandCards(java.util.UUID p0) {
        delegate.addPermissionToShowHandCards(p0);
    }

    @Override
    public void addPhyrexianToColors(mage.filter.FilterMana p0) {
        delegate.addPhyrexianToColors(p0);
    }

    @Override
    public void addPlayerToRequestedHandList(java.util.UUID p0, java.util.UUID p1) {
        delegate.addPlayerToRequestedHandList(p0, p1);
    }

    @Override
    public boolean addTargets(mage.abilities.Ability p0, mage.game.Game p1) {
        // a hook to preset targets while an ability is activated: a decision (test players script targets this way)
        return decideValue(p1, "addTargets", null, null, p0, () -> delegate.addTargets(p0, p1));
    }

    @Override
    public int announceX(int p0, int p1, java.lang.String p2, mage.game.Game p3, mage.abilities.Ability p4, boolean p5) {
        return decideValue(p3, "announceX", null, null, p4, () -> delegate.announceX(p0, p1, p2, p3, p4, p5));
    }

    @Override
    public boolean autoLoseGame() {
        return delegate.autoLoseGame();
    }

    @Override
    public void becomesActivePlayer() {
        delegate.becomesActivePlayer();
    }

    @Override
    public void beginTurn(mage.game.Game p0) {
        delegate.beginTurn(p0);
    }

    @Override
    public boolean canBeTargetedBy(mage.MageObject p0, java.util.UUID p1, mage.abilities.Ability p2, mage.game.Game p3) {
        return delegate.canBeTargetedBy(p0, p1, p2, p3);
    }

    @Override
    public boolean canJoinTable(mage.game.Table p0) {
        return delegate.canJoinTable(p0);
    }

    @Override
    public boolean canLose(mage.game.Game p0) {
        return delegate.canLose(p0);
    }

    @Override
    public boolean canLoseByZeroOrLessLife() {
        return delegate.canLoseByZeroOrLessLife();
    }

    @Override
    public boolean canPayLifeCost(mage.abilities.Ability p0) {
        return delegate.canPayLifeCost(p0);
    }

    @Override
    public boolean canPaySacrificeCost(mage.game.permanent.Permanent p0, mage.abilities.Ability p1, java.util.UUID p2, mage.game.Game p3) {
        return delegate.canPaySacrificeCost(p0, p1, p2, p3);
    }

    @Override
    public boolean canPlayLand() {
        return delegate.canPlayLand();
    }

    @Override
    public boolean canPlotFromTopOfLibrary() {
        return delegate.canPlotFromTopOfLibrary();
    }

    @Override
    public boolean canRespond() {
        return delegate.canRespond();
    }

    @Override
    public boolean cast(mage.abilities.SpellAbility p0, mage.game.Game p1, boolean p2, mage.ApprovingObject p3) {
        return delegate.cast(p0, p1, p2, p3);
    }

    @Override
    public boolean choose(mage.constants.Outcome p0, mage.cards.Cards p1, mage.target.TargetCard p2, mage.abilities.Ability p3, mage.game.Game p4) {
        return decideValue(p4, "chooseCards", p2, null, p3, () -> delegate.choose(p0, p1, p2, p3, p4));
    }

    @Override
    public boolean choose(mage.constants.Outcome p0, mage.choices.Choice p1, mage.game.Game p2) {
        return decideValue(p2, "chooseChoice", null, p1, null, () -> delegate.choose(p0, p1, p2));
    }

    @Override
    public boolean choose(mage.constants.Outcome p0, mage.target.Target p1, mage.abilities.Ability p2, mage.game.Game p3) {
        return decideValue(p3, "choose", p1, null, p2, () -> delegate.choose(p0, p1, p2, p3));
    }

    @Override
    public boolean choose(mage.constants.Outcome p0, mage.target.Target p1, mage.abilities.Ability p2, mage.game.Game p3, java.util.Map<java.lang.String, java.io.Serializable> p4) {
        return decideValue(p3, "chooseWithOptions", p1, null, p2, () -> delegate.choose(p0, p1, p2, p3, p4));
    }

    @Override
    public mage.abilities.SpellAbility chooseAbilityForCast(mage.cards.Card p0, mage.game.Game p1, boolean p2) {
        return decide(p1, "chooseAbilityForCast", null, null, null, () -> delegate.chooseAbilityForCast(p0, p1, p2),
                RecordingPlayer::describeChosenAbility, v -> (mage.abilities.SpellAbility) findChosenAbility(p1, p0, v));
    }

    @Override
    public mage.abilities.ActivatedAbility chooseLandOrSpellAbility(mage.cards.Card p0, mage.game.Game p1, boolean p2) {
        return decide(p1, "chooseLandOrSpellAbility", null, null, null, () -> delegate.chooseLandOrSpellAbility(p0, p1, p2),
                RecordingPlayer::describeChosenAbility, v -> (mage.abilities.ActivatedAbility) findChosenAbility(p1, p0, v));
    }

    @Override
    public mage.abilities.Mode chooseMode(mage.abilities.Modes p0, mage.abilities.Ability p1, mage.game.Game p2) {
        return decide(p2, "chooseMode", null, null, p1, () -> delegate.chooseMode(p0, p1, p2),
                mode -> mode == null ? null : mode.getId(), v -> v == null ? null : p0.get((java.util.UUID) v));
    }

    @Override
    public boolean chooseMulligan(mage.game.Game p0) {
        return decideValue(p0, "chooseMulligan", null, null, null, () -> delegate.chooseMulligan(p0));
    }

    @Override
    public boolean choosePile(mage.constants.Outcome p0, java.lang.String p1, java.util.List<? extends mage.cards.Card> p2, java.util.List<? extends mage.cards.Card> p3, mage.game.Game p4) {
        return decideValue(p4, "choosePile", null, null, null, () -> delegate.choosePile(p0, p1, p2, p3, p4));
    }

    @Override
    public int chooseReplacementEffect(java.util.Map<java.lang.String, java.lang.String> p0, java.util.Map<java.lang.String, mage.MageObject> p1, mage.game.Game p2) {
        return decideValue(p2, "chooseReplacementEffect", null, null, null, () -> delegate.chooseReplacementEffect(p0, p1, p2));
    }

    @Override
    public void chooseRingBearer(mage.game.Game p0) {
        delegate.chooseRingBearer(p0);
    }

    @Override
    public boolean chooseTarget(mage.constants.Outcome p0, mage.cards.Cards p1, mage.target.TargetCard p2, mage.abilities.Ability p3, mage.game.Game p4) {
        return decideValue(p4, "chooseTargetCards", p2, null, p3, () -> delegate.chooseTarget(p0, p1, p2, p3, p4));
    }

    @Override
    public boolean chooseTarget(mage.constants.Outcome p0, mage.target.Target p1, mage.abilities.Ability p2, mage.game.Game p3) {
        return decideValue(p3, "chooseTarget", p1, null, p2, () -> delegate.chooseTarget(p0, p1, p2, p3));
    }

    @Override
    public boolean chooseTargetAmount(mage.constants.Outcome p0, mage.target.TargetAmount p1, mage.abilities.Ability p2, mage.game.Game p3) {
        return decideValue(p3, "chooseTargetAmount", p1, null, p2, () -> delegate.chooseTargetAmount(p0, p1, p2, p3));
    }

    @Override
    public mage.abilities.TriggeredAbility chooseTriggeredAbility(java.util.List<mage.abilities.TriggeredAbility> p0, mage.game.Game p1) {
        return decide(p1, "chooseTriggeredAbility", null, null, null, () -> delegate.chooseTriggeredAbility(p0, p1),
                ability -> ability == null ? null : p0.indexOf(ability), v -> v == null ? null : p0.get((Integer) v));
    }

    @Override
    public boolean chooseUse(mage.constants.Outcome p0, java.lang.String p1, java.lang.String p2, java.lang.String p3, java.lang.String p4, mage.abilities.Ability p5, mage.game.Game p6) {
        return decideValue(p6, "chooseUse", null, null, p5, () -> delegate.chooseUse(p0, p1, p2, p3, p4, p5, p6));
    }

    @Override
    public boolean chooseUse(mage.constants.Outcome p0, java.lang.String p1, mage.abilities.Ability p2, mage.game.Game p3) {
        return decideValue(p3, "chooseUse", null, null, p2, () -> delegate.chooseUse(p0, p1, p2, p3));
    }

    @Override
    public void cleanUpOnMatchEnd() {
        delegate.cleanUpOnMatchEnd();
    }

    @Override
    public void concede(mage.game.Game p0) {
        delegate.concede(p0);
    }

    @Override
    public void construct(mage.game.tournament.Tournament p0, mage.cards.decks.Deck p1) {
        delegate.construct(p0, p1);
    }

    @Override
    public boolean controlPlayersTurn(mage.game.Game p0, java.util.UUID p1, java.lang.String p2) {
        return delegate.controlPlayersTurn(p0, p1, p2);
    }

    @Override
    public int damage(int p0, java.util.UUID p1, mage.abilities.Ability p2, mage.game.Game p3) {
        return delegate.damage(p0, p1, p2, p3);
    }

    @Override
    public int damage(int p0, java.util.UUID p1, mage.abilities.Ability p2, mage.game.Game p3, boolean p4, boolean p5) {
        return delegate.damage(p0, p1, p2, p3, p4, p5);
    }

    @Override
    public int damage(int p0, java.util.UUID p1, mage.abilities.Ability p2, mage.game.Game p3, boolean p4, boolean p5, java.util.List<java.util.UUID> p6) {
        return delegate.damage(p0, p1, p2, p3, p4, p5, p6);
    }

    @Override
    public int damage(int p0, mage.abilities.Ability p1, mage.game.Game p2) {
        return delegate.damage(p0, p1, p2);
    }

    @Override
    public void declareAttacker(java.util.UUID p0, java.util.UUID p1, mage.game.Game p2, boolean p3) {
        delegate.declareAttacker(p0, p1, p2, p3);
    }

    @Override
    public void declareBlocker(java.util.UUID p0, java.util.UUID p1, java.util.UUID p2, mage.game.Game p3) {
        delegate.declareBlocker(p0, p1, p2, p3);
    }

    @Override
    public void declareBlocker(java.util.UUID p0, java.util.UUID p1, java.util.UUID p2, mage.game.Game p3, boolean p4) {
        delegate.declareBlocker(p0, p1, p2, p3, p4);
    }

    @Override
    public void decreaseSpeed(mage.game.Game p0) {
        delegate.decreaseSpeed(p0);
    }

    @Override
    public boolean discard(mage.cards.Card p0, boolean p1, mage.abilities.Ability p2, mage.game.Game p3) {
        return delegate.discard(p0, p1, p2, p3);
    }

    @Override
    public mage.cards.Cards discard(int p0, boolean p1, boolean p2, mage.abilities.Ability p3, mage.game.Game p4) {
        return delegate.discard(p0, p1, p2, p3, p4);
    }

    @Override
    public mage.cards.Cards discard(int p0, int p1, boolean p2, mage.abilities.Ability p3, mage.game.Game p4) {
        return delegate.discard(p0, p1, p2, p3, p4);
    }

    @Override
    public mage.cards.Cards discard(mage.cards.Cards p0, boolean p1, mage.abilities.Ability p2, mage.game.Game p3) {
        return delegate.discard(p0, p1, p2, p3);
    }

    @Override
    public mage.cards.Card discardOne(boolean p0, boolean p1, mage.abilities.Ability p2, mage.game.Game p3) {
        return delegate.discardOne(p0, p1, p2, p3);
    }

    @Override
    public void discardToMax(mage.game.Game p0) {
        delegate.discardToMax(p0);
    }

    @Override
    public mage.players.Player.SurveilResult doSurveil(int p0, mage.abilities.Ability p1, mage.game.Game p2) {
        return delegate.doSurveil(p0, p1, p2);
    }

    @Override
    public int drawCards(int p0, mage.abilities.Ability p1, mage.game.Game p2) {
        return delegate.drawCards(p0, p1, p2);
    }

    @Override
    public int drawCards(int p0, mage.abilities.Ability p1, mage.game.Game p2, mage.game.events.GameEvent p3) {
        return delegate.drawCards(p0, p1, p2, p3);
    }

    @Override
    public void drew(mage.game.Game p0) {
        delegate.drew(p0);
    }

    @Override
    public void endOfTurn(mage.game.Game p0) {
        delegate.endOfTurn(p0);
    }

    @Override
    public void exchangeLife(mage.players.Player p0, mage.abilities.Ability p1, mage.game.Game p2) {
        delegate.exchangeLife(p0, p1, p2);
    }

    @Override
    public boolean flipCoin(mage.abilities.Ability p0, mage.game.Game p1, boolean p2) {
        return delegate.flipCoin(p0, p1, p2);
    }

    @Override
    public boolean flipCoinResult(mage.game.Game p0) {
        // only reached when a result is given from outside the rules (scripted tests): then it is a decision.
        // Rules code flips with the game's random source, inside the player (PlayerImpl.flipCoin)
        return decideValue(p0, "flipCoinResult", null, null, null, () -> delegate.flipCoinResult(p0));
    }

    @Override
    public java.util.List<java.lang.Boolean> flipCoins(mage.abilities.Ability p0, mage.game.Game p1, int p2, boolean p3) {
        return delegate.flipCoins(p0, p1, p2, p3);
    }

    @Override
    public int gainLife(int p0, mage.game.Game p1, mage.abilities.Ability p2) {
        return delegate.gainLife(p0, p1, p2);
    }

    @Override
    public mage.abilities.Abilities<mage.abilities.Ability> getAbilities() {
        return delegate.getAbilities();
    }

    @Override
    public java.util.List<mage.abilities.costs.AlternativeSourceCosts> getAlternativeSourceCosts() {
        return delegate.getAlternativeSourceCosts();
    }

    @Override
    public int getAmount(int p0, int p1, java.lang.String p2, mage.abilities.Ability p3, mage.game.Game p4) {
        return decideValue(p4, "getAmount", null, null, p3, () -> delegate.getAmount(p0, p1, p2, p3, p4));
    }

    @Override
    public java.util.List<java.util.UUID> getAttachments() {
        return delegate.getAttachments();
    }

    @Override
    public java.util.List<mage.game.permanent.Permanent> getAvailableAttackers(java.util.UUID p0, mage.game.Game p1) {
        return delegate.getAvailableAttackers(p0, p1);
    }

    @Override
    public java.util.List<mage.game.permanent.Permanent> getAvailableAttackers(mage.game.Game p0) {
        return delegate.getAvailableAttackers(p0);
    }

    @Override
    public java.util.List<mage.game.permanent.Permanent> getAvailableBlockers(mage.game.Game p0) {
        return delegate.getAvailableBlockers(p0);
    }

    @Override
    public java.util.List<java.util.List<mage.Mana>> getAvailableTriggeredMana() {
        return delegate.getAvailableTriggeredMana();
    }

    @Override
    public int getBufferTimeLeft() {
        return delegate.getBufferTimeLeft();
    }

    @Override
    public java.util.Map<java.util.UUID, mage.players.PlayerCastSourceIdWithAlternativeList> getCastSourceIdWithAlternateCosts() {
        return delegate.getCastSourceIdWithAlternateCosts();
    }

    @Override
    public void clearCastSourceIdWithAlternateCosts() {
        delegate.clearCastSourceIdWithAlternateCosts();
    }

    @Override
    public java.util.Set<java.util.UUID> getCommandersIds() {
        return delegate.getCommandersIds();
    }

    @Override
    public mage.players.net.UserData getControllingPlayersUserData(mage.game.Game p0) {
        return delegate.getControllingPlayersUserData(p0);
    }

    @Override
    public mage.counters.Counters getCountersAsCopy() {
        return delegate.getCountersAsCopy();
    }

    @Override
    public int getCountersCount(java.lang.String p0) {
        return delegate.getCountersCount(p0);
    }

    @Override
    public int getCountersCount(mage.counters.CounterType p0) {
        return delegate.getCountersCount(p0);
    }

    @Override
    public int getCountersTotalCount() {
        return delegate.getCountersTotalCount();
    }

    @Override
    public java.util.List<mage.designations.Designation> getDesignations() {
        return delegate.getDesignations();
    }

    @Override
    public mage.game.Graveyard getGraveyard() {
        return delegate.getGraveyard();
    }

    @Override
    public mage.cards.Cards getHand() {
        return delegate.getHand();
    }

    @Override
    public java.util.UUID getId() {
        return delegate.getId();
    }

    @Override
    public mage.constants.AbilityType getJustActivatedType() {
        return delegate.getJustActivatedType();
    }

    @Override
    public int getLandsPerTurn() {
        return delegate.getLandsPerTurn();
    }

    @Override
    public int getLandsPlayed() {
        return delegate.getLandsPlayed();
    }

    @Override
    public mage.players.Library getLibrary() {
        return delegate.getLibrary();
    }

    @Override
    public int getLife() {
        return delegate.getLife();
    }

    @Override
    public java.lang.String getLogName() {
        return delegate.getLogName();
    }

    @Override
    public mage.abilities.mana.ManaOptions getManaAvailable(mage.game.Game p0) {
        return delegate.getManaAvailable(p0);
    }

    @Override
    public mage.players.ManaPool getManaPool() {
        return delegate.getManaPool();
    }

    @Override
    public mage.game.match.MatchPlayer getMatchPlayer() {
        return delegate.getMatchPlayer();
    }

    @Override
    public int getMaxAttackedBy() {
        return delegate.getMaxAttackedBy();
    }

    @Override
    public int getMaxHandSize() {
        return delegate.getMaxHandSize();
    }

    @Override
    public java.util.List<java.lang.Integer> getMultiAmount(mage.constants.Outcome p0, java.util.List<java.lang.String> p1, int p2, int p3, int p4, mage.constants.MultiAmountType p5, mage.game.Game p6) {
        return decide(p6, "getMultiAmount", null, null, null, () -> delegate.getMultiAmount(p0, p1, p2, p3, p4, p5, p6),
                RecordingPlayer::describeList, RecordingPlayer::readList);
    }

    @Override
    public java.util.List<java.lang.Integer> getMultiAmountWithIndividualConstraints(mage.constants.Outcome p0, java.util.List<mage.util.MultiAmountMessage> p1, int p2, int p3, mage.constants.MultiAmountType p4, mage.game.Game p5) {
        return decide(p5, "getMultiAmount", null, null, null, () -> delegate.getMultiAmountWithIndividualConstraints(p0, p1, p2, p3, p4, p5),
                RecordingPlayer::describeList, RecordingPlayer::readList);
    }

    @Override
    public java.lang.String getName() {
        return delegate.getName();
    }

    @Override
    public boolean getPassedAllTurns() {
        return delegate.getPassedAllTurns();
    }

    @Override
    public boolean getPassedTurn() {
        return delegate.getPassedTurn();
    }

    @Override
    public boolean getPassedUntilEndOfTurn() {
        return delegate.getPassedUntilEndOfTurn();
    }

    @Override
    public boolean getPassedUntilEndStepBeforeMyTurn() {
        return delegate.getPassedUntilEndStepBeforeMyTurn();
    }

    @Override
    public boolean getPassedUntilNextMain() {
        return delegate.getPassedUntilNextMain();
    }

    @Override
    public boolean getPassedUntilStackResolved() {
        return delegate.getPassedUntilStackResolved();
    }

    @Override
    public java.util.EnumSet<mage.players.Player.PayLifeCostRestriction> getPayLifeCostRestrictions() {
        return delegate.getPayLifeCostRestrictions();
    }

    @Override
    public mage.filter.FilterMana getPhyrexianColors() {
        return delegate.getPhyrexianColors();
    }

    @Override
    public java.util.List<mage.abilities.ActivatedAbility> getPlayable(mage.game.Game p0, boolean p1) {
        return delegate.getPlayable(p0, p1);
    }

    @Override
    public java.util.Map<java.util.UUID, mage.abilities.ActivatedAbility> getPlayableActivatedAbilities(mage.MageObject p0, mage.constants.Zone p1, mage.game.Game p2) {
        return delegate.getPlayableActivatedAbilities(p0, p1, p2);
    }

    @Override
    public mage.players.PlayableObjectsList getPlayableObjects(mage.game.Game p0, mage.constants.Zone p1) {
        return delegate.getPlayableObjects(p0, p1);
    }

    @Override
    public java.util.List<mage.abilities.Ability> getPlayableOptions(mage.abilities.Ability p0, mage.game.Game p1) {
        return delegate.getPlayableOptions(p0, p1);
    }

    @Override
    public java.util.Set<java.util.UUID> getPlayersUnderYourControl() {
        return delegate.getPlayersUnderYourControl();
    }

    @Override
    public int getPriorityTimeLeft() {
        return delegate.getPriorityTimeLeft();
    }

    @Override
    public mage.constants.RangeOfInfluence getRange() {
        return delegate.getRange();
    }

    @Override
    public mage.game.permanent.Permanent getRingBearer(mage.game.Game p0) {
        return delegate.getRingBearer(p0);
    }

    @Override
    public mage.cards.Cards getSideboard() {
        return delegate.getSideboard();
    }

    @Override
    public int getSpeed() {
        return delegate.getSpeed();
    }

    @Override
    public int getStartingDeckSize() {
        return delegate.getStartingDeckSize();
    }

    @Override
    public int getStoredBookmark() {
        return delegate.getStoredBookmark();
    }

    @Override
    public boolean getStrictChooseMode() {
        return delegate.getStrictChooseMode();
    }

    @Override
    public java.util.UUID getTurnControlledBy() {
        return delegate.getTurnControlledBy();
    }

    @Override
    public java.util.List<java.util.UUID> getTurnControllers() {
        return delegate.getTurnControllers();
    }

    @Override
    public int getTurns() {
        return delegate.getTurns();
    }

    @Override
    public mage.players.net.UserData getUserData() {
        return delegate.getUserData();
    }

    @Override
    public java.util.Set<java.util.UUID> getUsersAllowedToSeeHandCards() {
        return delegate.getUsersAllowedToSeeHandCards();
    }

    @Override
    public boolean hasDesignation(mage.designations.DesignationType p0) {
        return delegate.hasDesignation(p0);
    }

    @Override
    public boolean hasDrew() {
        return delegate.hasDrew();
    }

    @Override
    public boolean hasIdleTimeout() {
        return delegate.hasIdleTimeout();
    }

    @Override
    public boolean hasLeft() {
        return delegate.hasLeft();
    }

    @Override
    public boolean hasLost() {
        return delegate.hasLost();
    }

    @Override
    public boolean hasOpponent(java.util.UUID p0, mage.game.Game p1) {
        return delegate.hasOpponent(p0, p1);
    }

    @Override
    public boolean hasPlayerInRange(java.util.UUID p0) {
        return delegate.hasPlayerInRange(p0);
    }

    @Override
    public boolean hasProtectionFrom(mage.MageObject p0, mage.game.Game p1) {
        return delegate.hasProtectionFrom(p0, p1);
    }

    @Override
    public boolean hasQuit() {
        return delegate.hasQuit();
    }

    @Override
    public boolean hasReachedNextTurnAfterLeaving() {
        return delegate.hasReachedNextTurnAfterLeaving();
    }

    @Override
    public boolean hasTimerTimeout() {
        return delegate.hasTimerTimeout();
    }

    @Override
    public boolean hasUserPermissionToSeeHand(java.util.UUID p0) {
        return delegate.hasUserPermissionToSeeHand(p0);
    }

    @Override
    public boolean hasWon() {
        return delegate.hasWon();
    }

    @Override
    public void idleTimeout(mage.game.Game p0) {
        delegate.idleTimeout(p0);
    }

    @Override
    public void increaseSpeed(mage.game.Game p0) {
        delegate.increaseSpeed(p0);
    }

    @Override
    public void incrementLandsPlayed() {
        delegate.incrementLandsPlayed();
    }

    @Override
    public void init(mage.game.Game p0) {
        delegate.init(p0);
    }

    @Override
    public void initLife(int p0) {
        delegate.initLife(p0);
    }

    @Override
    public void initSpeed(mage.game.Game p0) {
        delegate.initSpeed(p0);
    }

    @Override
    public void initStartingDeckSize() {
        delegate.initStartingDeckSize();
    }

    @Override
    public boolean isCanGainLife() {
        return delegate.isCanGainLife();
    }

    @Override
    public boolean isCanLoseLife() {
        return delegate.isCanLoseLife();
    }

    @Override
    public boolean isComputer() {
        return delegate.isComputer();
    }

    @Override
    public boolean isDrawsFromBottom() {
        return delegate.isDrawsFromBottom();
    }

    @Override
    public boolean isDrawsOnOpponentsTurn() {
        return delegate.isDrawsOnOpponentsTurn();
    }

    @Override
    public boolean isFastFailInTestMode() {
        return delegate.isFastFailInTestMode();
    }

    @Override
    public boolean isGameUnderControl() {
        return delegate.isGameUnderControl();
    }

    @Override
    public boolean isHuman() {
        return delegate.isHuman();
    }

    @Override
    public void setHuman(boolean p0) {
        delegate.setHuman(p0);
    }

    @Override
    public boolean isInGame() {
        return delegate.isInGame();
    }

    @Override
    public boolean isInPayManaMode() {
        return delegate.isInPayManaMode();
    }

    @Override
    public boolean isLifeTotalCanChange() {
        return delegate.isLifeTotalCanChange();
    }

    @Override
    public boolean isPassed() {
        return delegate.isPassed();
    }

    @Override
    public boolean isPlayerAllowedToRequestHand(java.util.UUID p0, java.util.UUID p1) {
        return delegate.isPlayerAllowedToRequestHand(p0, p1);
    }

    @Override
    public boolean isTestMode() {
        return delegate.isTestMode();
    }

    @Override
    public boolean isTopCardRevealed() {
        return delegate.isTopCardRevealed();
    }

    @Override
    public void leave() {
        delegate.leave();
    }

    @Override
    public void lookAtAllLibraries(mage.abilities.Ability p0, mage.game.Game p1) {
        delegate.lookAtAllLibraries(p0, p1);
    }

    @Override
    public void lookAtCards(java.lang.String p0, mage.cards.Card p1, mage.game.Game p2) {
        delegate.lookAtCards(p0, p1, p2);
    }

    @Override
    public void lookAtCards(java.lang.String p0, mage.cards.Cards p1, mage.game.Game p2) {
        delegate.lookAtCards(p0, p1, p2);
    }

    @Override
    public void lookAtCards(mage.abilities.Ability p0, java.lang.String p1, mage.cards.Cards p2, mage.game.Game p3) {
        delegate.lookAtCards(p0, p1, p2, p3);
    }

    @Override
    public boolean lookAtFaceDownCard(mage.cards.Card p0, mage.game.Game p1, int p2) {
        return delegate.lookAtFaceDownCard(p0, p1, p2);
    }

    @Override
    public int loseAllCounters(java.lang.String p0, mage.abilities.Ability p1, mage.game.Game p2) {
        return delegate.loseAllCounters(p0, p1, p2);
    }

    @Override
    public int loseAllCounters(mage.abilities.Ability p0, mage.game.Game p1) {
        return delegate.loseAllCounters(p0, p1);
    }

    @Override
    public void loseCounters(java.lang.String p0, int p1, mage.abilities.Ability p2, mage.game.Game p3) {
        delegate.loseCounters(p0, p1, p2, p3);
    }

    @Override
    public int loseLife(int p0, mage.game.Game p1, mage.abilities.Ability p2, boolean p3) {
        return delegate.loseLife(p0, p1, p2, p3);
    }

    @Override
    public int loseLife(int p0, mage.game.Game p1, mage.abilities.Ability p2, boolean p3, java.util.UUID p4) {
        return delegate.loseLife(p0, p1, p2, p3, p4);
    }

    @Override
    public boolean lost(mage.game.Game p0) {
        return delegate.lost(p0);
    }

    @Override
    public void lostForced(mage.game.Game p0) {
        delegate.lostForced(p0);
    }

    @Override
    public mage.cards.Cards millCards(int p0, mage.abilities.Ability p1, mage.game.Game p2) {
        return delegate.millCards(p0, p1, p2);
    }

    @Override
    public boolean moveCardToCommandWithInfo(mage.cards.Card p0, mage.abilities.Ability p1, mage.game.Game p2, mage.constants.Zone p3) {
        return delegate.moveCardToCommandWithInfo(p0, p1, p2, p3);
    }

    @Override
    public boolean moveCardToExileWithInfo(mage.cards.Card p0, java.util.UUID p1, java.lang.String p2, mage.abilities.Ability p3, mage.game.Game p4, mage.constants.Zone p5, boolean p6) {
        return delegate.moveCardToExileWithInfo(p0, p1, p2, p3, p4, p5, p6);
    }

    @Override
    public boolean moveCardToGraveyardWithInfo(mage.cards.Card p0, mage.abilities.Ability p1, mage.game.Game p2, mage.constants.Zone p3) {
        return delegate.moveCardToGraveyardWithInfo(p0, p1, p2, p3);
    }

    @Override
    public boolean moveCardToHandWithInfo(mage.cards.Card p0, mage.abilities.Ability p1, mage.game.Game p2, boolean p3) {
        return delegate.moveCardToHandWithInfo(p0, p1, p2, p3);
    }

    @Override
    public boolean moveCardToLibraryWithInfo(mage.cards.Card p0, mage.abilities.Ability p1, mage.game.Game p2, mage.constants.Zone p3, boolean p4, boolean p5) {
        return delegate.moveCardToLibraryWithInfo(p0, p1, p2, p3, p4, p5);
    }

    @Override
    public boolean moveCards(java.util.Set<? extends mage.cards.Card> p0, mage.constants.Zone p1, mage.abilities.Ability p2, mage.game.Game p3) {
        return delegate.moveCards(p0, p1, p2, p3);
    }

    @Override
    public boolean moveCards(java.util.Set<? extends mage.cards.Card> p0, mage.constants.Zone p1, mage.abilities.Ability p2, mage.game.Game p3, boolean p4, boolean p5, boolean p6, java.util.List<java.util.UUID> p7) {
        return delegate.moveCards(p0, p1, p2, p3, p4, p5, p6, p7);
    }

    @Override
    public boolean moveCards(mage.cards.Card p0, mage.constants.Zone p1, mage.abilities.Ability p2, mage.game.Game p3) {
        return delegate.moveCards(p0, p1, p2, p3);
    }

    @Override
    public boolean moveCards(mage.cards.Card p0, mage.constants.Zone p1, mage.abilities.Ability p2, mage.game.Game p3, boolean p4, boolean p5, boolean p6, java.util.List<java.util.UUID> p7) {
        return delegate.moveCards(p0, p1, p2, p3, p4, p5, p6, p7);
    }

    @Override
    public boolean moveCards(mage.cards.Cards p0, mage.constants.Zone p1, mage.abilities.Ability p2, mage.game.Game p3) {
        return delegate.moveCards(p0, p1, p2, p3);
    }

    @Override
    public boolean moveCardsToExile(java.util.Set<? extends mage.cards.Card> p0, mage.abilities.Ability p1, mage.game.Game p2, boolean p3, java.util.UUID p4, java.lang.String p5) {
        return delegate.moveCardsToExile(p0, p1, p2, p3, p4, p5);
    }

    @Override
    public boolean moveCardsToExile(mage.cards.Card p0, mage.abilities.Ability p1, mage.game.Game p2, boolean p3, java.util.UUID p4, java.lang.String p5) {
        return delegate.moveCardsToExile(p0, p1, p2, p3, p4, p5);
    }

    @Override
    public java.util.Set<mage.cards.Card> moveCardsToGraveyardWithInfo(java.util.Set<? extends mage.cards.Card> p0, mage.abilities.Ability p1, mage.game.Game p2, mage.constants.Zone p3) {
        return delegate.moveCardsToGraveyardWithInfo(p0, p1, p2, p3);
    }

    @Override
    public boolean moveCardsToHandWithInfo(mage.cards.Cards p0, mage.abilities.Ability p1, mage.game.Game p2, boolean p3) {
        return delegate.moveCardsToHandWithInfo(p0, p1, p2, p3);
    }

    @Override
    public void pass(mage.game.Game p0) {
        delegate.pass(p0);
    }

    @Override
    public void phasing(mage.game.Game p0) {
        delegate.phasing(p0);
    }

    @Override
    public void pickCard(java.util.List<mage.cards.Card> p0, mage.cards.decks.Deck p1, mage.game.draft.Draft p2) {
        delegate.pickCard(p0, p1, p2);
    }

    @Override
    public boolean playCard(mage.cards.Card p0, mage.game.Game p1, boolean p2, mage.ApprovingObject p3) {
        return delegate.playCard(p0, p1, p2, p3);
    }

    @Override
    public boolean playLand(mage.cards.Card p0, mage.game.Game p1, boolean p2) {
        return delegate.playLand(p0, p1, p2);
    }

    @Override
    public boolean playMana(mage.abilities.Ability p0, mage.abilities.costs.mana.ManaCost p1, java.lang.String p2, mage.game.Game p3) {
        return decideValue(p3, "playMana", null, null, p0, () -> delegate.playMana(p0, p1, p2, p3));
    }

    @Override
    public mage.players.Player prepareControllableProxy(mage.players.Player p0) {
        return delegate.prepareControllableProxy(p0);
    }

    @Override
    public boolean priority(mage.game.Game p0) {
        return decideValue(p0, "priority", null, null, null, () -> {
            if (p0.executingRollback()) {
                // the game unwinds to go back (a held game's seek, see GameTimeline.hold): a pass, without thinking
                delegate.pass(p0);
                return false;
            }
            return delegate.priority(p0);
        });
    }

    @Override
    public boolean putCardOnTopXOfLibrary(mage.cards.Card p0, mage.game.Game p1, mage.abilities.Ability p2, int p3, boolean p4) {
        return delegate.putCardOnTopXOfLibrary(p0, p1, p2, p3, p4);
    }

    @Override
    public boolean putCardsOnBottomOfLibrary(mage.cards.Card p0, mage.game.Game p1, mage.abilities.Ability p2) {
        return delegate.putCardsOnBottomOfLibrary(p0, p1, p2);
    }

    @Override
    public boolean putCardsOnBottomOfLibrary(mage.cards.Cards p0, mage.game.Game p1, mage.abilities.Ability p2, boolean p3) {
        return delegate.putCardsOnBottomOfLibrary(p0, p1, p2, p3);
    }

    @Override
    public boolean putCardsOnTopOfLibrary(mage.cards.Card p0, mage.game.Game p1, mage.abilities.Ability p2, boolean p3) {
        return delegate.putCardsOnTopOfLibrary(p0, p1, p2, p3);
    }

    @Override
    public boolean putCardsOnTopOfLibrary(mage.cards.Cards p0, mage.game.Game p1, mage.abilities.Ability p2, boolean p3) {
        return delegate.putCardsOnTopOfLibrary(p0, p1, p2, p3);
    }

    @Override
    public boolean putCardsOnTopXOfLibrary(mage.cards.Cards p0, mage.game.Game p1, mage.abilities.Ability p2, int p3, boolean p4) {
        return delegate.putCardsOnTopXOfLibrary(p0, p1, p2, p3, p4);
    }

    @Override
    public boolean putInGraveyard(mage.cards.Card p0, mage.game.Game p1) {
        return delegate.putInGraveyard(p0, p1);
    }

    @Override
    public void quit(mage.game.Game p0) {
        delegate.quit(p0);
    }

    @Override
    public boolean removeAttachment(mage.game.permanent.Permanent p0, mage.abilities.Ability p1, mage.game.Game p2) {
        return delegate.removeAttachment(p0, p1, p2);
    }

    @Override
    public boolean removeFromBattlefield(mage.game.permanent.Permanent p0, mage.abilities.Ability p1, mage.game.Game p2) {
        return delegate.removeFromBattlefield(p0, p1, p2);
    }

    @Override
    public boolean removeFromGraveyard(mage.cards.Card p0, mage.game.Game p1) {
        return delegate.removeFromGraveyard(p0, p1);
    }

    @Override
    public boolean removeFromHand(mage.cards.Card p0, mage.game.Game p1) {
        return delegate.removeFromHand(p0, p1);
    }

    @Override
    public boolean removeFromLibrary(mage.cards.Card p0, mage.game.Game p1) {
        return delegate.removeFromLibrary(p0, p1);
    }

    @Override
    public void reset() {
        delegate.reset();
    }

    @Override
    public void resetLandsPlayed() {
        delegate.resetLandsPlayed();
    }

    @Override
    public void resetOtherTurnsControlled() {
        delegate.resetOtherTurnsControlled();
    }

    @Override
    public void resetPassed() {
        delegate.resetPassed();
    }

    @Override
    public void resetPlayerPassedActions() {
        delegate.resetPlayerPassedActions();
    }

    @Override
    public void resetStoredBookmark(mage.game.Game p0) {
        delegate.resetStoredBookmark(p0);
    }

    @Override
    public mage.game.GameState restoreState(int p0, java.lang.String p1, mage.game.Game p2) {
        return delegate.restoreState(p0, p1, p2);
    }

    @Override
    public mage.game.GameState restoreStateKeepingStack(int p0, java.lang.String p1, mage.game.Game p2) {
        return delegate.restoreStateKeepingStack(p0, p1, p2);
    }

    @Override
    public void revealCards(java.lang.String p0, mage.cards.Cards p1, mage.game.Game p2) {
        delegate.revealCards(p0, p1, p2);
    }

    @Override
    public void revealCards(java.lang.String p0, mage.cards.Cards p1, mage.game.Game p2, boolean p3) {
        delegate.revealCards(p0, p1, p2, p3);
    }

    @Override
    public void revealCards(mage.abilities.Ability p0, java.lang.String p1, mage.cards.Cards p2, mage.game.Game p3) {
        delegate.revealCards(p0, p1, p2, p3);
    }

    @Override
    public void revealCards(mage.abilities.Ability p0, java.lang.String p1, mage.cards.Cards p2, mage.game.Game p3, boolean p4) {
        delegate.revealCards(p0, p1, p2, p3, p4);
    }

    @Override
    public void revealCards(mage.abilities.Ability p0, mage.cards.Cards p1, mage.game.Game p2) {
        delegate.revealCards(p0, p1, p2);
    }

    @Override
    public void revokePermissionToSeeHandCards() {
        delegate.revokePermissionToSeeHandCards();
    }

    @Override
    public java.util.List<java.lang.Integer> rollDice(mage.constants.Outcome p0, mage.abilities.Ability p1, mage.game.Game p2, int p3, int p4, int p5) {
        return delegate.rollDice(p0, p1, p2, p3, p4, p5);
    }

    @Override
    public int rollDice(mage.constants.Outcome p0, mage.abilities.Ability p1, mage.game.Game p2, int p3) {
        return delegate.rollDice(p0, p1, p2, p3);
    }

    @Override
    public int rollDieResult(int p0, mage.game.Game p1) {
        // same as flipCoinResult
        return decideValue(p1, "rollDieResult", null, null, null, () -> delegate.rollDieResult(p0, p1));
    }

    @Override
    public mage.constants.PlanarDieRollResult rollPlanarDie(mage.constants.Outcome p0, mage.abilities.Ability p1, mage.game.Game p2, int p3, int p4) {
        return delegate.rollPlanarDie(p0, p1, p2, p3, p4);
    }

    @Override
    public mage.constants.PlanarDieRollResult rollPlanarDie(mage.constants.Outcome p0, mage.abilities.Ability p1, mage.game.Game p2) {
        return delegate.rollPlanarDie(p0, p1, p2);
    }

    @Override
    public boolean scry(int p0, mage.abilities.Ability p1, mage.game.Game p2) {
        return delegate.scry(p0, p1, p2);
    }

    @Override
    public boolean searchLibrary(mage.target.common.TargetCardInLibrary p0, mage.abilities.Ability p1, mage.game.Game p2) {
        return delegate.searchLibrary(p0, p1, p2);
    }

    @Override
    public boolean searchLibrary(mage.target.common.TargetCardInLibrary p0, mage.abilities.Ability p1, mage.game.Game p2, java.util.UUID p3) {
        return delegate.searchLibrary(p0, p1, p2, p3);
    }

    @Override
    public boolean seekCard(mage.filter.FilterCard p0, mage.abilities.Ability p1, mage.game.Game p2) {
        return delegate.seekCard(p0, p1, p2);
    }

    @Override
    public int seekCards(java.util.List<mage.filter.FilterCard> p0, mage.abilities.Ability p1, mage.game.Game p2) {
        return delegate.seekCards(p0, p1, p2);
    }

    @Override
    public void selectAttackers(mage.game.Game p0, java.util.UUID p1) {
        decide(p0, "selectAttackers", null, null, null, () -> {
            delegate.selectAttackers(p0, p1);
            return null;
        }, v -> null, v -> null);
    }

    @Override
    public void selectBlockers(mage.abilities.Ability p0, mage.game.Game p1, java.util.UUID p2) {
        decide(p1, "selectBlockers", null, null, null, () -> {
            delegate.selectBlockers(p0, p1, p2);
            return null;
        }, v -> null, v -> null);
    }

    @Override
    public void sendPlayerAction(mage.constants.PlayerAction p0, mage.game.Game p1, java.lang.Object p2) {
        delegate.sendPlayerAction(p0, p1, p2);
    }

    @Override
    public void setAllowBadMoves(boolean p0) {
        delegate.setAllowBadMoves(p0);
    }

    @Override
    public void setBufferTimeLeft(int p0) {
        delegate.setBufferTimeLeft(p0);
    }

    @Override
    public void setCanGainLife(boolean p0) {
        delegate.setCanGainLife(p0);
    }

    @Override
    public void setCanLoseLife(boolean p0) {
        delegate.setCanLoseLife(p0);
    }

    @Override
    public void setCastSourceIdWithAlternateCosts(java.util.UUID p0, mage.abilities.costs.mana.ManaCosts<mage.abilities.costs.mana.ManaCost> p1, mage.abilities.costs.Costs<mage.abilities.costs.Cost> p2, mage.MageIdentifier p3) {
        delegate.setCastSourceIdWithAlternateCosts(p0, p1, p2, p3);
    }

    @Override
    public void setDrawsFromBottom(boolean p0) {
        delegate.setDrawsFromBottom(p0);
    }

    @Override
    public void setDrawsOnOpponentsTurn(boolean p0) {
        delegate.setDrawsOnOpponentsTurn(p0);
    }

    @Override
    public void setFastFailInTestMode(boolean p0) {
        delegate.setFastFailInTestMode(p0);
    }

    @Override
    public void setGameUnderYourControl(mage.game.Game p0, boolean p1) {
        delegate.setGameUnderYourControl(p0, p1);
    }

    @Override
    public void setGameUnderYourControl(mage.game.Game p0, boolean p1, boolean p2) {
        delegate.setGameUnderYourControl(p0, p1, p2);
    }

    @Override
    public void setJustActivatedType(mage.constants.AbilityType p0) {
        delegate.setJustActivatedType(p0);
    }

    @Override
    public void setLandsPerTurn(int p0) {
        delegate.setLandsPerTurn(p0);
    }

    @Override
    public void setLife(int p0, mage.game.Game p1, mage.abilities.Ability p2) {
        delegate.setLife(p0, p1, p2);
    }

    @Override
    public void setLifeTotalCanChange(boolean p0) {
        delegate.setLifeTotalCanChange(p0);
    }

    @Override
    public void setLoseByZeroOrLessLife(boolean p0) {
        delegate.setLoseByZeroOrLessLife(p0);
    }

    @Override
    public void setMatchPlayer(mage.game.match.MatchPlayer p0) {
        delegate.setMatchPlayer(p0);
    }

    @Override
    public void setMaxAttackedBy(int p0) {
        delegate.setMaxAttackedBy(p0);
    }

    @Override
    public void setMaxHandSize(int p0) {
        delegate.setMaxHandSize(p0);
    }

    @Override
    public void setPayManaMode(boolean p0) {
        delegate.setPayManaMode(p0);
    }

    @Override
    public void setPlotFromTopOfLibrary(boolean p0) {
        delegate.setPlotFromTopOfLibrary(p0);
    }

    @Override
    public void setPriorityTimeLeft(int p0) {
        delegate.setPriorityTimeLeft(p0);
    }

    @Override
    public void setReachedNextTurnAfterLeaving(boolean p0) {
        delegate.setReachedNextTurnAfterLeaving(p0);
    }

    @Override
    public void setResponseBoolean(java.lang.Boolean p0) {
        delegate.setResponseBoolean(p0);
    }

    @Override
    public void setResponseInteger(java.lang.Integer p0) {
        delegate.setResponseInteger(p0);
    }

    @Override
    public void setResponseManaType(java.util.UUID p0, mage.constants.ManaType p1) {
        delegate.setResponseManaType(p0, p1);
    }

    @Override
    public void setResponseString(java.lang.String p0) {
        delegate.setResponseString(p0);
    }

    @Override
    public void setResponseUUID(java.util.UUID p0) {
        delegate.setResponseUUID(p0);
    }

    @Override
    public void setStoredBookmark(int p0) {
        delegate.setStoredBookmark(p0);
    }

    @Override
    public void setTechnicalResult(boolean p0) {
        delegate.setTechnicalResult(p0);
    }

    @Override
    public void setTestMode(boolean p0) {
        delegate.setTestMode(p0);
    }

    @Override
    public void setTopCardRevealed(boolean p0) {
        delegate.setTopCardRevealed(p0);
    }

    @Override
    public void setTurnControlledBy(java.util.UUID p0) {
        delegate.setTurnControlledBy(p0);
    }

    @Override
    public void setUserData(mage.players.net.UserData p0) {
        delegate.setUserData(p0);
    }

    @Override
    public boolean shuffleCardsToLibrary(mage.cards.Card p0, mage.game.Game p1, mage.abilities.Ability p2) {
        return delegate.shuffleCardsToLibrary(p0, p1, p2);
    }

    @Override
    public boolean shuffleCardsToLibrary(mage.cards.Cards p0, mage.game.Game p1, mage.abilities.Ability p2) {
        return delegate.shuffleCardsToLibrary(p0, p1, p2);
    }

    @Override
    public void shuffleLibrary(mage.abilities.Ability p0, mage.game.Game p1) {
        delegate.shuffleLibrary(p0, p1);
    }

    @Override
    public void sideboard(mage.game.match.Match p0, mage.cards.decks.Deck p1) {
        delegate.sideboard(p0, p1);
    }

    @Override
    public void signalPlayerCheat() {
        delegate.signalPlayerCheat();
    }

    @Override
    public void signalPlayerConcede(boolean p0) {
        delegate.signalPlayerConcede(p0);
    }

    @Override
    public void skip() {
        delegate.skip();
    }

    @Override
    public boolean surveil(int p0, mage.abilities.Ability p1, mage.game.Game p2) {
        return delegate.surveil(p0, p1, p2);
    }

    @Override
    public void timerTimeout(mage.game.Game p0) {
        delegate.timerTimeout(p0);
    }

    @Override
    public boolean triggerAbility(mage.abilities.TriggeredAbility p0, mage.game.Game p1) {
        return delegate.triggerAbility(p0, p1);
    }

    @Override
    public void untap(mage.game.Game p0) {
        delegate.untap(p0);
    }

    @Override
    public void updateRange(mage.game.Game p0) {
        delegate.updateRange(p0);
    }

    @Override
    public void useDeck(mage.cards.decks.Deck p0, mage.game.Game p1) {
        delegate.useDeck(p0, p1);
    }

    @Override
    public void won(mage.game.Game p0) {
        delegate.won(p0);
    }

}
