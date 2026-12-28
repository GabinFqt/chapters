package com.gabinx.chapters.logic;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * What recipes output, kept while the game runs. A recipe viewer starts again at each login with new recipe objects,
 * most of them equal to the last ones. {@code K} names a recipe and {@code C} is its content: a recipe that changed
 * under the same name is not found.
 */
public final class OutputMemory<K, C, V> {
    private record Known<C, V>(C content, V outputs) {
    }

    private Map<K, Known<C, V>> last = Map.of();
    private Map<K, Known<C, V>> current = new HashMap<>();

    public Optional<V> find(K recipe, C content) {
        Known<C, V> known = current.getOrDefault(recipe, last.get(recipe));
        if (known == null || !known.content.equals(content)) {
            return Optional.empty();
        }
        current.put(recipe, known);
        return Optional.of(known.outputs);
    }

    public void remember(K recipe, C content, V outputs) {
        current.put(recipe, new Known<>(content, outputs));
    }

    /** Every recipe of this start was asked for or remembered. The others are gone, so they are forgotten. */
    public void forgetUnused() {
        last = current;
        current = new HashMap<>();
    }

    public int size() {
        return last.size();
    }
}
