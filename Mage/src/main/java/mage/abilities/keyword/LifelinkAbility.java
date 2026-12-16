package mage.abilities.keyword;

import mage.util.ObjectIds;
import mage.abilities.MageSingleton;
import mage.abilities.StaticAbility;
import mage.abilities.icon.CardIconImpl;
import mage.constants.Zone;

import java.io.ObjectStreamException;

/**
 * @author BetaSteward_at_googlemail.com
 */
public class LifelinkAbility extends StaticAbility implements MageSingleton {

    private static final LifelinkAbility instance;

    static {
        instance = ObjectIds.createStatic(LifelinkAbility.class, LifelinkAbility::new);
        instance.addIcon(CardIconImpl.ABILITY_LIFELINK);
    }

    private Object readResolve() throws ObjectStreamException {
        return instance;
    }

    public static LifelinkAbility getInstance() {
        return instance;
    }

    private LifelinkAbility() {
        super(Zone.ALL, null);
    }

    @Override
    public String getRule() {
        return "lifelink";
    }

    @Override
    public LifelinkAbility copy() {
        return instance;
    }

}
