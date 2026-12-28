package com.gabinx.chapters;

import com.gabinx.chapters.logic.EntryHider;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntryHiderTest {
    /** A list like REI's: nothing goes back into the middle of it. */
    private static final class FakeList implements EntryHider.Shown<String> {
        private final List<String> entries = new ArrayList<>(List.of("a", "b", "c", "d", "e"));
        private int moved;

        @Override
        public List<String> entries() {
            return List.copyOf(entries);
        }

        @Override
        public void remove(Set<String> gone) {
            assertTrue(entries.removeIf(gone::contains));
        }

        @Override
        public void append(List<String> back) {
            moved += back.size();
            entries.addAll(back);
        }
    }

    private final FakeList list = new FakeList();
    private final EntryHider<String> hider = new EntryHider<>(list);

    @Test
    void anUnlockedEntryComesBackToItsPlace() {
        assertTrue(hide("b", "d"));
        assertEquals(List.of("a", "c", "e"), list.entries);

        assertTrue(hide("b"));
        assertEquals(List.of("a", "c", "d", "e"), list.entries);
        assertEquals(2, list.moved, "only what belongs after the entry should move");

        assertTrue(hide());
        assertEquals(List.of("a", "b", "c", "d", "e"), list.entries);
    }

    @Test
    void oneStageCanShowAndHideAtTheSameTime() {
        hide("a", "c");
        assertTrue(hide("b", "e"));
        assertEquals(List.of("a", "c", "d"), list.entries);
    }

    @Test
    void theViewerIsLeftAloneWhenNothingChanges() {
        assertFalse(hide());
        hide("b");
        assertFalse(hide("b", "not in the list"));
    }

    @Test
    void whatAnotherModRemovedStaysRemoved() {
        hide("b");
        list.entries.remove("d");
        hide();
        assertEquals(List.of("a", "b", "c", "e"), list.entries);
    }

    @Test
    void whatAnotherModAddedFollowsTheLocks() {
        hide("b");
        list.entries.add("f");
        hide("f");
        assertEquals(List.of("a", "b", "c", "d", "e"), list.entries);
        hide();
        assertEquals(List.of("a", "b", "c", "d", "e", "f"), list.entries);
    }

    /** Two equal entries are two entries, as REI's own list allows. */
    @Test
    void entriesAreComparedByIdentity() {
        String twin = new String("a");
        list.entries.add(twin);
        assertTrue(hider.apply(entry -> entry == twin));
        assertEquals(List.of("a", "b", "c", "d", "e"), list.entries);
    }

    private boolean hide(String... entries) {
        return hider.apply(Set.of(entries)::contains);
    }
}
