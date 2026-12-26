package mage.game.match;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * @author alver415
 */
public class MatchOptionsCheckTest {

    @Test
    public void variantDeckTypesNeedTheirGameTypes() {
        assertTrue(MatchOptionsCheck.fits("Commander Free For All", "Variant Magic - Commander"));
        assertTrue(MatchOptionsCheck.fits("Commander Two Player Duel", "Variant Magic - Duel Commander"));
        assertTrue(MatchOptionsCheck.fits("Commander Free For All", "Limited - Commander"));
        assertTrue(MatchOptionsCheck.fits("Brawl Free For All", "Variant Magic - Brawl"));
        assertTrue(MatchOptionsCheck.fits("Oathbreaker Two Player Duel", "Variant Magic - Oathbreaker"));
        assertTrue(MatchOptionsCheck.fits("Tiny Leaders Two Player Duel", "Variant Magic - Tiny Leaders"));
        assertTrue(MatchOptionsCheck.fits("Momir Basic Free For All", "Variant Magic - Momir Basic"));
        assertTrue(MatchOptionsCheck.fits("Freeform Commander Free For All", "Variant Magic - Freeform Commander"));
        assertTrue(MatchOptionsCheck.fits("Freeform Unlimited Commander", "Variant Magic - Freeform Unlimited Commander"));

        assertFalse(MatchOptionsCheck.fits("Free For All", "Variant Magic - Brawl"));
        assertFalse(MatchOptionsCheck.fits("Free For All", "Limited - Commander"));
        assertFalse(MatchOptionsCheck.fits("Commander Free For All", "Variant Magic - Brawl"));
        assertFalse(MatchOptionsCheck.fits("Two Player Duel", "Variant Magic - Tiny Leaders"));
        assertFalse(MatchOptionsCheck.fits("Free For All", "Variant Magic - Momir Basic"));
        // A Freeform Commander deck takes only a Freeform Commander game.
        assertFalse(MatchOptionsCheck.fits("Commander Free For All", "Variant Magic - Freeform Commander"));
    }

    @Test
    public void variantGameTypesNeedTheirDeckTypes() {
        assertFalse(MatchOptionsCheck.fits("Commander Free For All", "Constructed - Modern"));
        assertFalse(MatchOptionsCheck.fits("Brawl Two Player Duel", "Variant Magic - Commander"));
        assertFalse(MatchOptionsCheck.fits("Oathbreaker Free For All", "Constructed - Vintage"));
    }

    @Test
    public void plainTypesGoWithAnyPlainType() {
        assertTrue(MatchOptionsCheck.fits("Free For All", "Constructed - Modern"));
        assertTrue(MatchOptionsCheck.fits("Two Player Duel", "Limited"));
    }

    @Test
    public void problemsAreSaidOnce() {
        MatchOptions options = new MatchOptions("table", "Free For All", false);
        options.setDeckType("Variant Magic - Brawl");
        assertEquals(1, MatchOptionsCheck.problems(options).size());
        assertEquals("Deck type Brawl needs also a Brawl game type", MatchOptionsCheck.problems(options).get(0));
        // Both sides wrong, with the same words: said once.
        assertEquals(1, MatchOptionsCheck.problems("Commander Free For All", "Constructed - Modern").size());
    }

    @Test
    public void limitedFollowsTheDeckType() {
        assertTrue(MatchOptionsCheck.isLimited("Limited"));
        assertTrue(MatchOptionsCheck.isLimited("Limited - Commander"));
        assertTrue(MatchOptionsCheck.isLimited("Variant Magic - Freeform Unlimited Commander"));
        assertFalse(MatchOptionsCheck.isLimited("Variant Magic - Commander"));
    }
}
