package com.gabinx.chapters.logic;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * Which stacks a recipe viewer still lists, which ones Chapters has taken out of its list, and which ones are on their
 * way in either direction. The viewer takes some microseconds for each stack, so a large change is handed over in
 * batches, and the locks may change again in between.
 * <p>
 * After {@link #follow}, call {@link #search} until it is over, then {@link #takeLeaving} and {@link #takeReturning}.
 * <p>
 * {@code K} is the id that locks use. A stack that somebody else took out of the list is unknown here and stays out. Not
 * thread safe.
 */
public final class ListedStacks<K, T> {
    /** Locked, and still in the list. */
    private final Map<K, List<T>> leaving = new LinkedHashMap<>();
    /** Locked, and taken out. */
    private final Map<K, List<T>> removed = new HashMap<>();
    /** Unlocked, and not back in the list yet. */
    private final Map<K, List<T>> returning = new LinkedHashMap<>();

    /** The stacks of the list that were not looked at since the last change, and the ids to look for. */
    private Iterator<T> toSearch = Collections.emptyIterator();
    private final Set<K> searched = new HashSet<>();
    private final Function<T, K> idOf;
    private BiPredicate<K, T> isLocked = (id, stack) -> false;

    /** @param idOf {@code null} for a stack that no lock can name */
    public ListedStacks(Function<T, K> idOf) {
        this.idOf = idOf;
    }

    /**
     * Follows new locks.
     *
     * @param ids      the ids whose locks may have changed. Any other stack stays as it is
     * @param listed   what the viewer lists now, copied here
     * @param isLocked for these ids and those of the calls before
     */
    public void follow(Set<K> ids, Collection<T> listed, BiPredicate<K, T> isLocked) {
        this.isLocked = isLocked;
        if (ids.isEmpty()) {
            return;
        }
        if (!toSearch.hasNext()) {
            searched.clear();
        }
        searched.addAll(ids);
        toSearch = new ArrayList<>(listed).iterator();
        for (K id : searched) {
            // Nothing has happened to these yet: the search finds those that are still locked.
            leaving.remove(id);
            List<T> out = removed.remove(id);
            List<T> onTheirWayBack = returning.remove(id);
            sort(id, out);
            sort(id, onTheirWayBack);
        }
    }

    /** Stacks that are out of the list, under the new locks. */
    private void sort(K id, @Nullable List<T> out) {
        if (out != null) {
            for (T stack : out) {
                add(isLocked.test(id, stack) ? removed : returning, id, stack);
            }
        }
    }

    public boolean isSearching() {
        return toSearch.hasNext();
    }

    /** Looks at up to {@code max} stacks of the list for those that are locked now. */
    public void search(int max) {
        for (int i = 0; i < max && toSearch.hasNext(); i++) {
            T stack = toSearch.next();
            K id = idOf.apply(stack);
            if (id != null && searched.contains(id) && isLocked.test(id, stack)) {
                add(leaving, id, stack);
            }
        }
    }

    public boolean isSettled() {
        return !isSearching() && leaving.isEmpty() && returning.isEmpty();
    }

    /** Up to {@code max} stacks that the caller must take out of the list now. */
    public List<T> takeLeaving(int max) {
        Map<K, List<T>> taken = take(leaving, max);
        taken.forEach((id, stacks) -> removed.computeIfAbsent(id, key -> new ArrayList<>()).addAll(stacks));
        return flat(taken.values());
    }

    /** Up to {@code max} stacks that the caller must put back into the list now. */
    public List<T> takeReturning(int max) {
        return flat(take(returning, max).values());
    }

    /** Every stack of the id that is locked, whether it has left the list yet or not. */
    public List<T> locked(K id) {
        List<T> stacks = new ArrayList<>(all(removed, id));
        stacks.addAll(all(leaving, id));
        return stacks;
    }

    /** One id can have thousands of stacks, so it may be cut in the middle. */
    private static <K, T> Map<K, List<T>> take(Map<K, List<T>> waiting, int max) {
        Map<K, List<T>> taken = new LinkedHashMap<>();
        int left = max;
        var ids = waiting.entrySet().iterator();
        while (left > 0 && ids.hasNext()) {
            Map.Entry<K, List<T>> next = ids.next();
            List<T> stacks = next.getValue();
            if (stacks.size() <= left) {
                taken.put(next.getKey(), stacks);
                ids.remove();
            } else {
                List<T> part = stacks.subList(stacks.size() - left, stacks.size());
                taken.put(next.getKey(), new ArrayList<>(part));
                part.clear();
            }
            left -= taken.get(next.getKey()).size();
        }
        return taken;
    }

    private static <K, T> List<T> all(Map<K, List<T>> stacks, K id) {
        return stacks.getOrDefault(id, List.of());
    }

    private static <K, T> void add(Map<K, List<T>> stacks, K id, T stack) {
        stacks.computeIfAbsent(id, key -> new ArrayList<>()).add(stack);
    }

    private static <T> List<T> flat(Collection<List<T>> stacks) {
        List<T> flat = new ArrayList<>();
        stacks.forEach(flat::addAll);
        return flat;
    }
}
