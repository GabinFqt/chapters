package com.gabinx.chapters.logic;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/** How much the stages lock, for the log: a pack that suddenly locks half as much has lost something. */
public final class LockTotals {
    private LockTotals() {
    }

    /** Such as {@code They lock 7483 items, 12 fluids}. Tags and mods count for what they hold. */
    public static String of(LockIndex index) {
        String totals = Arrays.stream(ContentKind.values())
                .filter(kind -> count(index, kind) > 0)
                .map(kind -> count(index, kind) + " " + (count(index, kind) == 1 ? kind.noun() : kind.listKey()))
                .collect(Collectors.joining(", "));
        return totals.isEmpty() ? "They lock nothing" : "They lock " + totals;
    }

    private static int count(LockIndex index, ContentKind kind) {
        if (kind != ContentKind.ITEM || index.variants().isEmpty()) {
            return index.stages(kind).size();
        }
        Set<Object> items = new HashSet<>(index.stages(kind).keySet());
        items.addAll(index.variants().keySet());
        return items.size();
    }
}
