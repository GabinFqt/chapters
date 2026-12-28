package com.gabinx.chapters.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HeldRefusalTest {
    private final Object recipe = new Object();
    private final Object result = new Object();
    private final Object locks = new Object();
    private final HeldRefusal refusal = new HeldRefusal();

    @Test
    void nothingStandsBeforeTheFirstRefusal() {
        assertFalse(refusal.stands(null, result, locks, 0));
    }

    @Test
    void standsUntilOneOfThemChanges() {
        refusal.hold(recipe, result, locks, 3);
        assertTrue(refusal.stands(recipe, result, locks, 3));
        assertFalse(refusal.stands(new Object(), result, locks, 3));
        assertFalse(refusal.stands(recipe, new Object(), locks, 3));
        assertFalse(refusal.stands(recipe, result, new Object(), 3));
        assertFalse(refusal.stands(recipe, result, locks, 4));
    }
}
