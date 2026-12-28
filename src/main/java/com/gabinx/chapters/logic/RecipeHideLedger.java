package com.gabinx.chapters.logic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Exact record of the recipes Chapters hid in a recipe viewer, and of the locks each one is hidden for.
 * A recipe comes back only from this record, and only once its last lock is gone, so a recipe hidden by the pack
 * or by another mod is never revealed. {@code L} identifies a lock, {@code R} a recipe; both are used as hash keys.
 */
public final class RecipeHideLedger<L, R> {
    private final Map<L, Set<R>> recipesByLock = new HashMap<>();
    private final Map<R, Integer> lockCounts = new HashMap<>();

    /** True when Chapters itself hides this recipe. */
    public boolean holds(R recipe) {
        return lockCounts.containsKey(recipe);
    }

    /** True when this lock hides at least one recipe. */
    public boolean knows(L lock) {
        return recipesByLock.containsKey(lock);
    }

    /** True when this lock is one of the reasons why Chapters hides this recipe. */
    public boolean holds(L lock, R recipe) {
        return recipesByLock.getOrDefault(lock, Set.of()).contains(recipe);
    }

    /**
     * Records that {@code lock} hides {@code recipe}. Recording the same pair twice counts once.
     *
     * @return true when no lock held the recipe before: the caller must hide it now
     */
    public boolean hold(L lock, R recipe) {
        return recipesByLock.computeIfAbsent(lock, key -> new LinkedHashSet<>()).add(recipe)
                && lockCounts.merge(recipe, 1, Integer::sum) == 1;
    }

    /**
     * Forgets these locks. Unknown locks are ignored.
     *
     * @return the recipes no other lock holds, each one once: the caller must show them again
     */
    public List<R> release(Collection<L> locks) {
        List<R> free = new ArrayList<>();
        for (L lock : locks) {
            for (R recipe : recipesByLock.getOrDefault(lock, Set.of())) {
                if (lockCounts.merge(recipe, -1, (count, change) -> count + change == 0 ? null : count + change) == null) {
                    free.add(recipe);
                }
            }
            recipesByLock.remove(lock);
        }
        return free;
    }

    public void clear() {
        recipesByLock.clear();
        lockCounts.clear();
    }
}
