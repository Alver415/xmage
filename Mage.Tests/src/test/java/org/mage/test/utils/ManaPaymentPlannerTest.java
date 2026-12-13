package org.mage.test.utils;

import mage.abilities.costs.mana.ManaCostsImpl;
import mage.constants.ManaType;
import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.util.ManaPaymentPlanner;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * {@link ManaPaymentPlanner}: which free mana sources pay a cost, and no plan unless all of it is paid.
 */
public class ManaPaymentPlannerTest extends CardTestPlayerBase {

    private List<ManaPaymentPlanner.Step> plan(String cost) {
        setStopAt(1, PhaseStep.PRECOMBAT_MAIN);
        execute();
        return ManaPaymentPlanner.plan(currentGame, playerA.getId(), new ManaCostsImpl<>(cost));
    }

    /** The plan as "card name: mana type" lines, sorted. */
    private String describe(List<ManaPaymentPlanner.Step> plan) {
        Assert.assertNotNull("expected a plan", plan);
        Map<String, Integer> lines = new TreeMap<>();
        for (ManaPaymentPlanner.Step step : plan) {
            String name = currentGame.getPermanent(step.ability.getSourceId()).getName();
            lines.merge(name + ": " + step.type.name(), 1, Integer::sum);
        }
        StringBuilder sb = new StringBuilder();
        lines.forEach((line, count) -> sb.append(sb.length() == 0 ? "" : ", ").append(line).append(count > 1 ? " x" + count : ""));
        return sb.toString();
    }

    @Test
    public void colorTightCostUsesTheDualForTheColorOnlyItMakes() {
        addCard(Zone.BATTLEFIELD, playerA, "Forest");
        addCard(Zone.BATTLEFIELD, playerA, "Plains");
        addCard(Zone.BATTLEFIELD, playerA, "Tundra");
        Assert.assertEquals("Forest: GREEN, Plains: WHITE, Tundra: BLUE", describe(plan("{W}{U}{G}")));
    }

    @Test
    public void genericIsPaidBySingleColorLandsBeforeTheDual() {
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Tundra");
        addCard(Zone.BATTLEFIELD, playerA, "Island");
        Assert.assertEquals("Island: BLUE, Plains: WHITE", describe(plan("{1}{U}")));
    }

    @Test
    public void aSourceOfTwoManaPaysTwoGeneric() {
        addCard(Zone.BATTLEFIELD, playerA, "Sol Ring");
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 2);
        Assert.assertEquals("Forest: GREEN, Sol Ring: COLORLESS", describe(plan("{2}{G}")));
    }

    @Test
    public void landsGoBeforeManaCreatures() {
        addCard(Zone.BATTLEFIELD, playerA, "Birds of Paradise");
        addCard(Zone.BATTLEFIELD, playerA, "Mountain");
        Assert.assertEquals("Mountain: RED", describe(plan("{R}")));
    }

    @Test
    public void hybridTakesEitherColor() {
        addCard(Zone.BATTLEFIELD, playerA, "Island");
        Assert.assertEquals("Island: BLUE", describe(plan("{W/U}")));
    }

    @Test
    public void withoutACompletePaymentThereIsNoPlan() {
        addCard(Zone.BATTLEFIELD, playerA, "Forest");
        addCard(Zone.BATTLEFIELD, playerA, "Plains");
        Assert.assertNull(plan("{U}{G}"));
    }

    @Test
    public void notEnoughManaForTheGenericPartIsNoPlanEither() {
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 2);
        Assert.assertNull(plan("{2}{G}"));
    }

    @Test
    public void abilitiesThatCostLifeAreLeftToThePlayer() {
        addCard(Zone.BATTLEFIELD, playerA, "Adarkar Wastes");
        Assert.assertEquals("Adarkar Wastes: COLORLESS", describe(plan("{1}")));
        Assert.assertNull(ManaPaymentPlanner.plan(currentGame, playerA.getId(), new ManaCostsImpl<>("{W}")));
    }

    @Test
    public void landsThatHurtWhenTappedAreLeftToThePlayer() {
        addCard(Zone.BATTLEFIELD, playerA, "City of Brass");
        Assert.assertNull(plan("{R}"));
    }

    @Test
    public void anyColorSourcesPayWhatIsMissing() {
        addCard(Zone.BATTLEFIELD, playerA, "Birds of Paradise");
        addCard(Zone.BATTLEFIELD, playerA, "Forest");
        Assert.assertEquals("Birds of Paradise: BLACK, Forest: GREEN", describe(plan("{B}{G}")));
    }

    @Test
    public void colorlessSymbolsNeedColorlessMana() {
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 2);
        Assert.assertNull(plan("{C}"));
        ManaType type = ManaPaymentPlanner.plan(currentGame, playerA.getId(), new ManaCostsImpl<>("{G}")).get(0).type;
        Assert.assertEquals(ManaType.GREEN, type);
    }
}
