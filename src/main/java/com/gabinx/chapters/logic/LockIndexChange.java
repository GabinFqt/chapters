package com.gabinx.chapters.logic;

import net.minecraft.resources.Identifier;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * What makes one {@link LockIndex} into another, for a client that has the first one.
 *
 * @param changed         the content that is new or has other stages or flags, as the second index has it
 * @param removed         by kind, the content that no stage lists any more. Kinds without any are left out
 * @param removedVariants the items without a lock on some of their stacks any more
 */
public record LockIndexChange(
        LockIndex changed, Map<ContentKind, Set<Identifier>> removed, Set<Identifier> removedVariants) {
    public static LockIndexChange between(LockIndex from, LockIndex to) {
        LockIndex.Builder changed = new LockIndex.Builder();
        Map<ContentKind, Set<Identifier>> removed = new LinkedHashMap<>();
        for (ContentKind kind : ContentKind.values()) {
            Set<Identifier> changedIds = new HashSet<>();
            for (Identifier id : to.stages(kind).keySet()) {
                if (!sameLocks(from, to, kind, id)) {
                    changedIds.add(id);
                }
            }
            if (!changedIds.isEmpty()) {
                changed.put(kind, only(changedIds, to.stages(kind)));
                for (Restriction flag : kind.clientFlags()) {
                    changed.put(kind, flag, only(changedIds, to.stages(kind, flag)));
                }
            }
            Set<Identifier> gone = missingFrom(to.stages(kind), from.stages(kind));
            if (!gone.isEmpty()) {
                removed.put(kind, gone);
            }
        }
        Map<Identifier, List<VariantLock>> variants = new LinkedHashMap<>();
        to.variants().forEach((item, locks) -> {
            if (!locks.equals(from.variants().get(item))) {
                variants.put(item, locks);
            }
        });
        return new LockIndexChange(
                changed.putVariants(variants).build(), removed, missingFrom(to.variants(), from.variants()));
    }

    private static boolean sameLocks(LockIndex from, LockIndex to, ContentKind kind, Identifier id) {
        Set<Identifier> before = from.stages(kind).get(id);
        if (before == null || !StageGroups.sameLocks(before, to.stages(kind).get(id))) {
            return false;
        }
        for (Restriction flag : kind.clientFlags()) {
            if (!Objects.equals(from.stages(kind, flag).get(id), to.stages(kind, flag).get(id))) {
                return false;
            }
        }
        return true;
    }

    private static <T> Map<Identifier, T> only(Set<Identifier> ids, Map<Identifier, T> all) {
        Map<Identifier, T> some = new LinkedHashMap<>();
        for (Identifier id : ids) {
            T value = all.get(id);
            if (value != null) {
                some.put(id, value);
            }
        }
        return some;
    }

    private static Set<Identifier> missingFrom(Map<Identifier, ?> now, Map<Identifier, ?> before) {
        Set<Identifier> missing = new HashSet<>();
        for (Identifier id : before.keySet()) {
            if (!now.containsKey(id)) {
                missing.add(id);
            }
        }
        return missing;
    }

    /** @param from the index this change was made from. With another one the result is wrong: compare its hash. */
    public LockIndex applyTo(LockIndex from) {
        LockIndex.Builder next = new LockIndex.Builder();
        for (ContentKind kind : ContentKind.values()) {
            Set<Identifier> gone = removed.getOrDefault(kind, Set.of());
            Set<Identifier> replaced = changed.stages(kind).keySet();
            next.put(kind, edited(from.stages(kind), gone, replaced, changed.stages(kind)));
            for (Restriction flag : kind.clientFlags()) {
                next.put(kind, flag, edited(from.stages(kind, flag), gone, replaced, changed.stages(kind, flag)));
            }
        }
        return next.putVariants(
                edited(from.variants(), removedVariants, Collections.emptySet(), changed.variants())).build();
    }

    /** @param replaced also the ids that {@code added} leaves out: a flag that was turned off */
    private static <T> Map<Identifier, T> edited(
            Map<Identifier, T> before,
            Set<Identifier> gone,
            Set<Identifier> replaced,
            Map<Identifier, T> added
    ) {
        if (gone.isEmpty() && replaced.isEmpty() && added.isEmpty()) {
            return before;
        }
        Map<Identifier, T> next = new LinkedHashMap<>(before);
        gone.forEach(next::remove);
        replaced.forEach(next::remove);
        next.putAll(added);
        return next;
    }
}
