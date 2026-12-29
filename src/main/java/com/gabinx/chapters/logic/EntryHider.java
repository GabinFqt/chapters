package com.gabinx.chapters.logic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Hides entries in the list of a recipe viewer that can only remove entries and add some at its end.
 * <p>
 * An entry that comes back takes its old place: the visible entries that belong after it are moved behind it. What
 * another mod removed from the list in the meantime stays removed, and what it added follows the locks too.
 * <p>
 * Entries are compared by identity. Not thread safe.
 */
public final class EntryHider<E> {
    /** The list that the player scrolls. Sets given to it compare by identity. */
    public interface Shown<E> {
        List<E> entries();

        void remove(Set<E> entries);

        void append(List<E> entries);
    }

    private final Shown<E> shown;
    /** Everything the viewer would list without locks, in its order. */
    private List<E> all = new ArrayList<>();
    /** Those of {@link #all} that this object took out of the list. */
    private Set<E> hidden = identitySet(List.of());

    public EntryHider(Shown<E> shown) {
        this.shown = shown;
    }

    /**
     * Makes the list show exactly what {@code hides} refuses.
     *
     * @return false when the list was right already, and nothing was asked of the viewer
     */
    public boolean apply(Predicate<E> hides) {
        followOtherMods();
        Set<E> nextHidden = identitySet(List.of());
        Set<E> toRemove = identitySet(List.of());
        List<E> toAppend = new ArrayList<>();
        for (E entry : all) {
            boolean wasHidden = hidden.contains(entry);
            if (hides.test(entry)) {
                nextHidden.add(entry);
                if (!wasHidden) {
                    toRemove.add(entry);
                }
            } else if (wasHidden) {
                toAppend.add(entry);
            } else if (!toAppend.isEmpty()) {
                toRemove.add(entry);
                toAppend.add(entry);
            }
        }
        hidden = nextHidden;
        if (!toRemove.isEmpty()) {
            shown.remove(toRemove);
        }
        if (!toAppend.isEmpty()) {
            shown.append(toAppend);
        }
        return !toRemove.isEmpty() || !toAppend.isEmpty();
    }

    private void followOtherMods() {
        List<E> listed = shown.entries();
        Set<E> unknown = identitySet(listed);
        List<E> next = new ArrayList<>(listed.size() + hidden.size());
        for (E entry : all) {
            if (unknown.remove(entry) || hidden.contains(entry)) {
                next.add(entry);
            }
        }
        for (E entry : listed) {
            if (unknown.contains(entry)) {
                next.add(entry);
            }
        }
        all = next;
    }

    private static <E> Set<E> identitySet(Collection<E> entries) {
        Set<E> set = Collections.newSetFromMap(new IdentityHashMap<>(entries.size()));
        set.addAll(entries);
        return set;
    }
}
