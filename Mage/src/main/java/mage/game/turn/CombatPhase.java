package mage.game.turn;

import mage.constants.TurnPhase;
import mage.constants.PhaseStep;
import mage.game.Game;
import mage.game.events.GameEvent.EventType;

import java.util.UUID;

/**
 * @author BetaSteward_at_googlemail.com
 */
public class CombatPhase extends Phase {

    public CombatPhase() {
        this.type = TurnPhase.COMBAT;
        this.event = EventType.COMBAT_PHASE;
        this.preEvent = EventType.COMBAT_PHASE_PRE;
        this.postEvent = EventType.COMBAT_PHASE_POST;
        this.steps.add(new BeginCombatStep());
        this.steps.add(new DeclareAttackersStep());
        this.steps.add(new DeclareBlockersStep());
        this.steps.add(new CombatDamageStep(true));
        this.steps.add(new CombatDamageStep(false));
        this.steps.add(new EndOfCombatStep());
    }

    protected CombatPhase(final CombatPhase phase) {
        super(phase);
    }

    /** Continue the copied, empty-stack combat through its remaining damage steps. */
    public void previewDamage(Game game) {
        if (!game.isCombatDamagePreview()) {
            throw new IllegalArgumentException("A combat preview requires an isolated simulation");
        }
        UUID active = game.getActivePlayerId();
        PhaseStep from = currentStep.getType();
        if (currentStep.getStepPart() == Step.StepPart.PRE) {
            // The selection already exists in the copy. Finalize it using the normal declaration events.
            currentStep.resumeBeginStep(game, active);
            currentStep.beginPriority(game, active);
            game.checkStateAndTriggered();
            game.applyEffects();
        }
        postPriority(game, active);
        for (Step next : steps) {
            boolean hypotheticalBlocks = next.getType() == PhaseStep.DECLARE_BLOCKERS && from == PhaseStep.DECLARE_ATTACKERS;
            boolean firstStrike = next.getType() == PhaseStep.FIRST_COMBAT_DAMAGE && from != PhaseStep.FIRST_COMBAT_DAMAGE;
            if (!hypotheticalBlocks && !firstStrike && next.getType() != PhaseStep.COMBAT_DAMAGE) {
                continue;
            }
            currentStep = next;
            if (next.skipStep(game, active)) {
                continue;
            }
            game.getState().increaseStepNum();
            prePriority(game, active);
            if (next.getType() == PhaseStep.COMBAT_DAMAGE) {
                return;
            }
            // Resolve deaths and continuous effects before assigning the next batch.
            currentStep.beginPriority(game, active);
            game.checkStateAndTriggered();
            if (game.checkIfGameIsOver()) {
                return;
            }
            game.applyEffects();
            postPriority(game, active);
        }
    }

    @Override
    public CombatPhase copy() {
        return new CombatPhase(this);
    }

}
