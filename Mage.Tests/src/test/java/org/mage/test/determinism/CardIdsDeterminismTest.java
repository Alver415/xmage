package org.mage.test.determinism;

import mage.cards.Card;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.cards.ExpansionSet;
import mage.cards.Sets;
import mage.util.IdGenerator;
import mage.util.ObjectIds;
import org.junit.Assert;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A card takes the same ids each time it is created, also the first time, when its classes are loaded: else a game or
 * a draft from a seed would go on with other ids than the same one before it in this JVM.
 */
public class CardIdsDeterminismTest {

    @Test
    public void test_EveryCard() {
        Set<Class<?>> checked = new HashSet<>();
        List<String> errors = new ArrayList<>();
        for (ExpansionSet set : Sets.getInstance().values()) {
            for (ExpansionSet.SetCardInfo info : set.getSetCardInfo()) {
                if (checked.add(info.getCardClass()) && !nextIdAfter(set, info).equals(nextIdAfter(set, info))) {
                    errors.add(info.getCardClass().getName());
                }
            }
        }
        Assert.assertTrue("checked " + checked.size() + " cards", checked.size() > 30000);
        Assert.assertTrue("Cards that take other ids the first time (see ObjectIds.createStatic):\n"
                + String.join("\n", errors), errors.isEmpty());
    }

    /**
     * The id that comes after those of the card.
     */
    private static UUID nextIdAfter(ExpansionSet set, ExpansionSet.SetCardInfo info) {
        try (ObjectIds.Scope ignored = ObjectIds.use(new IdGenerator(1))) {
            Card card = CardImpl.createCard(info.getCardClass(), new CardSetInfo(
                    info.getName(), set.getCode(), info.getCardNumber(), info.getRarity(), info.getGraphicInfo()));
            Assert.assertNotNull(info.getName(), card);
            return ObjectIds.newId();
        }
    }
}
