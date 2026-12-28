package com.gabinx.chapters.logic;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ListedStacksTest {
    /** Written {@code id:variant}. */
    private final List<String> viewer = new ArrayList<>();
    private final ListedStacks<String, String> stacks = new ListedStacks<>(ListedStacksTest::idOf);

    private static String idOf(String stack) {
        return stack.substring(0, stack.indexOf(':'));
    }

    private void lock(Set<String> changed, Set<String> locked) {
        stacks.follow(changed, viewer, (id, stack) -> locked.contains(id) || locked.contains(stack));
    }

    /** One step of the search, or one call to the viewer in each direction. */
    private void batch(int max) {
        if (stacks.isSearching()) {
            stacks.search(10 * max);
            return;
        }
        viewer.removeAll(stacks.takeLeaving(max));
        viewer.addAll(stacks.takeReturning(max));
    }

    private void finish() {
        while (!stacks.isSettled()) {
            batch(3);
        }
    }

    @Test
    void anIdWithMoreStacksThanABatchLeavesInParts() {
        viewer.addAll(List.of("book:1", "book:2", "book:3", "stick:1"));
        lock(Set.of("book"), Set.of("book"));
        batch(2);
        assertEquals(4, viewer.size(), "the first step only searches");
        batch(2);
        assertEquals(2, viewer.size());
        assertFalse(stacks.isSettled());
        assertEquals(3, stacks.locked("book").size(), "those that have not left yet count too");
        batch(2);
        assertEquals(List.of("stick:1"), viewer);
        assertTrue(stacks.isSettled());
    }

    @Test
    void oneStackOfAnIdCanBeLocked() {
        viewer.addAll(List.of("potion:strength", "potion:speed"));
        lock(Set.of("potion"), Set.of("potion:strength"));
        finish();
        assertEquals(List.of("potion:speed"), viewer);
        lock(Set.of("potion"), Set.of("potion"));
        finish();
        assertEquals(List.of(), viewer);
        lock(Set.of("potion"), Set.of("potion:strength"));
        finish();
        assertEquals(List.of("potion:speed"), viewer);
    }

    /** The locks change while a batch of the last change is still waiting. */
    @Test
    void anyOrderOfChangesEndsWithTheLastLocks() {
        for (int seed = 0; seed < 300; seed++) {
            Random random = new Random(seed);
            ListedStacksTest test = new ListedStacksTest();
            Set<String> free = new HashSet<>();
            for (int id = 0; id < 6; id++) {
                for (int variant = 0; variant < 4; variant++) {
                    test.viewer.add("item" + id + ":" + variant);
                }
            }
            // Taken out by somebody else: nothing here may bring it back.
            test.viewer.remove("item0:0");
            free.addAll(test.viewer);
            Set<String> locked = new HashSet<>();
            for (int change = 0; change < 20; change++) {
                Set<String> changed = new HashSet<>();
                for (int i = random.nextInt(4); i >= 0; i--) {
                    String id = "item" + random.nextInt(6);
                    String lock = random.nextBoolean() ? id : id + ":" + random.nextInt(4);
                    changed.add(id);
                    if (!locked.remove(lock)) {
                        locked.add(lock);
                    }
                }
                test.lock(changed, locked);
                for (int batches = random.nextInt(4); batches > 0; batches--) {
                    test.batch(1 + random.nextInt(5));
                }
            }
            test.finish();
            Set<String> expected = new HashSet<>(free);
            expected.removeIf(stack -> locked.contains(stack) || locked.contains(idOf(stack)));
            assertEquals(expected.size(), test.viewer.size(), "seed " + seed);
            assertEquals(expected, new HashSet<>(test.viewer), "seed " + seed);
        }
    }

    @Test
    void aBatchFollowsWhatTheLastOnesCost() {
        BatchSize size = new BatchSize(10);
        assertEquals(10, size.within(1_000));
        size.took(10, 100);
        assertEquals(100, size.within(1_000));
        size.took(100, 3_000);
        assertEquals(50, size.within(1_000));
        assertEquals(10, size.within(0), "work must come to an end");
    }
}
