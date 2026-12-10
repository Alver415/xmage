package mage.cards.o;

import mage.MageInt;
import mage.MageObjectReference;
import mage.abilities.Ability;
import mage.abilities.common.CastFromGraveyardOnceDuringEachOfYourTurnAbility;
import mage.abilities.effects.OneShotEffect;
import mage.abilities.effects.common.counter.AddCounterEnteringCreatureEffect;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.constants.CardType;
import mage.constants.Outcome;
import mage.constants.SubType;
import mage.constants.WatcherScope;
import mage.counters.CounterType;
import mage.filter.FilterCard;
import mage.filter.common.FilterArtifactCard;
import mage.game.Game;
import mage.game.events.GameEvent;
import mage.game.stack.Spell;
import mage.watchers.Watcher;

import java.util.UUID;

/**
 * @author Claude
 */
public final class OverflowSubmatrix extends CardImpl {

    private static final FilterCard filter = new FilterArtifactCard("an artifact creature spell");

    static {
        filter.add(CardType.CREATURE.getPredicate());
    }

    public OverflowSubmatrix(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.ARTIFACT, CardType.CREATURE}, "{2}{B}");

        this.subtype.add(SubType.BORG);
        this.power = new MageInt(3);
        this.toughness = new MageInt(3);

        // Once during each of your turns, you may cast an artifact creature spell from your graveyard. If you cast a spell this way, that artifact creature enters with a finality counter on it.
        Ability ability = new CastFromGraveyardOnceDuringEachOfYourTurnAbility(filter);
        ability.addEffect(new OverflowSubmatrixFinalityEffect());
        ability.addWatcher(new OverflowSubmatrixWatcher());
        this.addAbility(ability);
    }

    private OverflowSubmatrix(final OverflowSubmatrix card) {
        super(card);
    }

    @Override
    public OverflowSubmatrix copy() {
        return new OverflowSubmatrix(this);
    }
}

/**
 * Rules text and marker for the cast permission; the counter itself is added by {@link OverflowSubmatrixWatcher}
 */
class OverflowSubmatrixFinalityEffect extends OneShotEffect {

    OverflowSubmatrixFinalityEffect() {
        super(Outcome.Benefit);
        staticText = "If you cast a spell this way, that artifact creature enters with a finality counter on it";
    }

    private OverflowSubmatrixFinalityEffect(final OverflowSubmatrixFinalityEffect effect) {
        super(effect);
    }

    @Override
    public OverflowSubmatrixFinalityEffect copy() {
        return new OverflowSubmatrixFinalityEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        return true;
    }
}

class OverflowSubmatrixWatcher extends Watcher {

    OverflowSubmatrixWatcher() {
        super(WatcherScope.GAME);
    }

    @Override
    public void watch(GameEvent event, Game game) {
        if (event.getType() != GameEvent.EventType.SPELL_CAST
                || event.getApprovingObject() == null
                || event.getApprovingObject().getApprovingAbility()
                .getEffects()
                .stream()
                .noneMatch(OverflowSubmatrixFinalityEffect.class::isInstance)) {
            return;
        }
        Spell spell = game.getSpell(event.getTargetId());
        if (spell != null) {
            game.getState().addEffect(new AddCounterEnteringCreatureEffect(
                    new MageObjectReference(spell.getCard(), game),
                    CounterType.FINALITY.createInstance(), Outcome.UnboostCreature
            ), spell.getSpellAbility());
        }
    }
}
