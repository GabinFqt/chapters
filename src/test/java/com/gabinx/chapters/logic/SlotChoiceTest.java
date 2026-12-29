package com.gabinx.chapters.logic;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class SlotChoiceTest {
    private static final Predicate<String> LOCKED = Set.of("x", "y")::contains;
    private static final Predicate<String> NONE = one -> false;

    @Test
    void aSlotWithoutALockIsLeftAlone() {
        List<String> accepted = List.of("a", "b");
        assertSame(accepted, SlotChoice.shown(accepted, LOCKED, "b"::equals));
        assertSame(accepted, SlotChoice.sorted(accepted, LOCKED, "b"::equals));
        List<String> one = List.of("x");
        assertSame(one, SlotChoice.shown(one, LOCKED, NONE));
    }

    @Test
    void lockedOnesAreNotShown() {
        assertEquals(List.of("a", "b"), SlotChoice.shown(List.of("x", "a", "y", "b"), LOCKED, NONE));
    }

    @Test
    void whatThePlayerCarriesIsShownAlone() {
        assertEquals(List.of("b"), SlotChoice.shown(List.of("x", "a", "b"), LOCKED, "b"::equals));
    }

    @Test
    void carryingALockedOneChangesNothing() {
        assertEquals(List.of("a"), SlotChoice.shown(List.of("x", "a"), LOCKED, "x"::equals));
        assertEquals(List.of("a", "x"), SlotChoice.sorted(List.of("x", "a"), LOCKED, "x"::equals));
    }

    @Test
    void theFirstStaysWhenAllAreLocked() {
        assertEquals(List.of("x"), SlotChoice.shown(List.of("x", "y"), LOCKED, NONE));
        assertEquals(List.of("x"), SlotChoice.shown(Arrays.asList(null, "x", "y"), LOCKED, NONE));
    }

    @Test
    void aSlotThatMayStayEmptyStillMay() {
        assertEquals(Arrays.asList(null, "a"), SlotChoice.shown(Arrays.asList(null, "x", "a"), LOCKED, NONE));
    }

    @Test
    void lockedOnesGoLast() {
        assertEquals(List.of("b", "a", "x", "y"), SlotChoice.sorted(List.of("x", "a", "y", "b"), LOCKED, "b"::equals));
    }
}
