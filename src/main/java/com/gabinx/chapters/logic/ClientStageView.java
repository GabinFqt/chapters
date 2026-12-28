package com.gabinx.chapters.logic;

import net.minecraft.resources.Identifier;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Client-side mirror of owned stages + lock index; computes sets hidden from recipe viewers.
 */
public final class ClientStageView {
    private final Set<Identifier> stages = new LinkedHashSet<>();
    private volatile LockIndex index = LockIndex.EMPTY;

    public synchronized void setStages(Set<Identifier> next) {
        stages.clear();
        if (next != null) {
            stages.addAll(next);
        }
    }

    public synchronized void addStage(Identifier stage) {
        stages.add(stage);
    }

    public synchronized void removeStage(Identifier stage) {
        stages.remove(stage);
    }

    public synchronized Set<Identifier> snapshotStages() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(stages));
    }

    /** {@link LockRules#isLocked} for the mirrored stages. */
    public synchronized boolean isLocked(Set<Identifier> definingStages) {
        return LockRules.isLocked(definingStages, stages);
    }

    public synchronized void replaceIndex(LockIndex next) {
        index = next;
    }

    public LockIndex index() {
        return index;
    }

    /**
     * Ids the recipe viewer hides for the current stages: one consistent snapshot of stages and index. Kinds with
     * nothing to hide are left out, so two of them are equal when they hide the same ids.
     */
    public record Hidden(Map<ContentKind, Set<Identifier>> ids) {
        public static final Hidden NOTHING = new Hidden(Map.of());

        public Hidden {
            Map<ContentKind, Set<Identifier>> copy = new EnumMap<>(ContentKind.class);
            ids.forEach((kind, hidden) -> {
                if (!hidden.isEmpty()) {
                    copy.put(kind, Collections.unmodifiableSet(hidden));
                }
            });
            ids = Collections.unmodifiableMap(copy);
        }

        public Set<Identifier> of(ContentKind kind) {
            return ids.getOrDefault(kind, Collections.emptySet());
        }
    }

    /**
     * Content locked for the current stages whose locking stages enable {@code hideInJei}. Filled buckets follow
     * their fluid, so {@code catalog} maps each hidden fluid to its bucket item.
     */
    public synchronized Hidden hidden(ContentCatalog catalog) {
        Map<ContentKind, Set<Identifier>> hidden = new EnumMap<>(ContentKind.class);
        for (ContentKind kind : ContentKind.values()) {
            if (kind.clientFlags().contains(Restriction.JEI)) {
                hidden.put(kind, computeFlagRestricted(
                        index.stages(kind), index.stages(kind, Restriction.JEI), stages));
            }
        }
        if (catalog != null) {
            for (Identifier fluidId : hidden.get(ContentKind.FLUID)) {
                hidden.get(ContentKind.ITEM).addAll(catalog.bucketItemsForFluid(fluidId));
            }
        }
        return new Hidden(hidden);
    }

    /**
     * Matches {@link StageBook#isRestricted}: locked on the full defining set, and present in the
     * flag-filtered index (at least one defining stage enables that flag).
     */
    public static Set<Identifier> computeFlagRestricted(
            Map<Identifier, Set<Identifier>> lockIndex,
            Map<Identifier, Set<Identifier>> flagIndex,
            Set<Identifier> activeStages
    ) {
        Set<Identifier> restricted = new LinkedHashSet<>();
        if (lockIndex == null || lockIndex.isEmpty() || flagIndex == null || flagIndex.isEmpty()) {
            return restricted;
        }
        Set<Identifier> owned = activeStages == null ? Set.of() : activeStages;
        // The flag index only lists ids that are also in the lock index, and is usually the smaller one.
        for (Identifier id : flagIndex.keySet()) {
            if (LockRules.isLocked(lockIndex.get(id), owned)) {
                restricted.add(id);
            }
        }
        return restricted;
    }
}
