package com.gabinx.chapters;

import com.gabinx.chapters.logic.BudgetedQueue;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BudgetedQueueTest {
    private long now;
    private final BudgetedQueue<String> queue = new BudgetedQueue<>(10, () -> now);
    private final List<String> done = new ArrayList<>();

    private void slice(long nanosPerEntry) {
        queue.runSlice(entry -> {
            done.add(entry);
            now += nanosPerEntry;
        });
    }

    @Test
    void aSliceStopsWhenTheBudgetIsSpentAndTheNextOneGoesOn() {
        List.of("a", "b", "c").forEach(queue::add);
        slice(5);
        assertEquals(List.of("a", "b"), done);
        assertFalse(queue.isEmpty());
        slice(5);
        assertEquals(List.of("a", "b", "c"), done);
        assertTrue(queue.isEmpty());
    }

    @Test
    void anEntryLongerThanTheBudgetIsStillDone() {
        queue.add("slow");
        queue.add("next");
        slice(1_000);
        assertEquals(List.of("slow"), done);
    }

    /** Content unlocked again before its recipes were hidden. */
    @Test
    void aRemovedEntryIsNotDone() {
        queue.add("a");
        queue.add("b");
        queue.remove("a");
        slice(1);
        assertEquals(List.of("b"), done);
    }
}
