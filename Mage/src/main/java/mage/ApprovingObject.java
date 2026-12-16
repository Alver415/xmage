package mage;

import mage.abilities.Ability;
import mage.game.Game;

import java.io.Serializable;

/**
 *
 * @author LevelX2
 */
public class ApprovingObject implements Serializable {
        
    private final Ability approvingAbility;
    private final MageObjectReference approvingMageObjectReference;
    
    public ApprovingObject(Ability source, Game game) {
        this.approvingAbility = source;
        this.approvingMageObjectReference = new MageObjectReference(source.getSourceId(), game);
    }

    public Ability getApprovingAbility() {
        return approvingAbility;
    }

    public MageObjectReference getApprovingMageObjectReference() {
        return approvingMageObjectReference;
    }

    /**
     * Deterministic instead of Object's identity hash: approving objects are kept in hash sets, and their order
     * decides which permission a cast uses, so it must be the same when a game is replayed. Equals is still identity.
     */
    @Override
    public int hashCode() {
        return 31 * approvingAbility.hashCode() + approvingMageObjectReference.hashCode();
    }

}
