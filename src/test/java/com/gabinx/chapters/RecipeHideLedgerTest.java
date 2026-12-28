package com.gabinx.chapters;

import com.gabinx.chapters.logic.RecipeHideLedger;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeHideLedgerTest {
    private final RecipeHideLedger<String, String> ledger = new RecipeHideLedger<>();

    @Test
    void aRecipeComesBackOnlyWithItsLastLock() {
        assertTrue(ledger.hold("stone", "crush"), "the first lock hides the recipe");
        assertFalse(ledger.hold("diamond", "crush"), "the second lock finds it already hidden");

        assertEquals(List.of(), ledger.release(List.of("stone")));
        assertTrue(ledger.holds("crush"));
        assertEquals(List.of("crush"), ledger.release(List.of("diamond")));
        assertFalse(ledger.holds("crush"));
    }

    @Test
    void locksReleasedTogetherReturnTheirSharedRecipeOnce() {
        ledger.hold("stone", "crush");
        ledger.hold("diamond", "crush");
        ledger.hold("diamond", "polish");

        assertEquals(List.of("crush", "polish"), ledger.release(List.of("stone", "diamond")));
    }

    @Test
    void theSamePairRecordedTwiceNeedsOneRelease() {
        assertTrue(ledger.hold("stone", "crush"));
        assertFalse(ledger.hold("stone", "crush"));

        assertEquals(List.of("crush"), ledger.release(List.of("stone")));
    }

    @Test
    void aLockThatHidNothingReturnsNothing() {
        ledger.hold("stone", "crush");

        assertEquals(List.of(), ledger.release(List.of("dirt")), "a recipe hidden by somebody else is never recorded");
        assertTrue(ledger.holds("crush"));
    }
}
