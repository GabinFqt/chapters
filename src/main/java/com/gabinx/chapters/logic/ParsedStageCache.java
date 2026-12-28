package com.gabinx.chapters.logic;

import net.minecraft.resources.Identifier;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Parsed form of string stage sets (FTB Teams {@code TEAM_STAGES}), reused while the strings are unchanged.
 * <p>
 * {@link #get} runs on every lock check, so it must not walk the set: it only compares the set object and its size,
 * which already shows a set that was replaced, and a stage added or removed in place. The owner of the strings calls
 * {@link #invalidate} when it hears of any other change.
 */
public final class ParsedStageCache<K> {
    private final Map<K, Entry> entries = new ConcurrentHashMap<>();

    /** Unmodifiable stage ids parsed from {@code raw}; invalid ids are skipped. */
    public Set<Identifier> get(K key, Set<String> raw) {
        Entry cached = entries.get(key);
        if (cached != null && cached.raw == raw && cached.size == raw.size()) {
            return cached.parsed;
        }
        Set<Identifier> parsed = new LinkedHashSet<>();
        for (String s : raw) {
            Identifier id = Identifier.tryParse(s);
            if (id != null) {
                parsed.add(id);
            }
        }
        Set<Identifier> frozen = Collections.unmodifiableSet(parsed);
        entries.put(key, new Entry(raw, raw.size(), frozen));
        return frozen;
    }

    /** The strings of this key may have changed. */
    public void invalidate(K key) {
        entries.remove(key);
    }

    public void clear() {
        entries.clear();
    }

    private record Entry(Set<String> raw, int size, Set<Identifier> parsed) {
    }
}
