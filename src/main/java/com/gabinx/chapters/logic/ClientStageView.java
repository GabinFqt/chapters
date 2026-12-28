package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Client-side mirror of owned stages + lock index; computes sets hidden from recipe viewers.
 */
public final class ClientStageView {
    private final Set<ResourceLocation> stages = new LinkedHashSet<>();
    private volatile LockIndex index = LockIndex.EMPTY;

    public synchronized void setStages(Set<ResourceLocation> next) {
        stages.clear();
        if (next != null) {
            stages.addAll(next);
        }
    }

    public synchronized void addStage(ResourceLocation stage) {
        stages.add(stage);
    }

    public synchronized void removeStage(ResourceLocation stage) {
        stages.remove(stage);
    }

    public synchronized Set<ResourceLocation> snapshotStages() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(stages));
    }

    /** {@link LockRules#isLocked} for the mirrored stages. */
    public synchronized boolean isLocked(Set<ResourceLocation> definingStages) {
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
    public record Hidden(Map<ContentKind, Set<ResourceLocation>> ids) {
        public static final Hidden NOTHING = new Hidden(Map.of());

        public Hidden {
            Map<ContentKind, Set<ResourceLocation>> copy = new EnumMap<>(ContentKind.class);
            ids.forEach((kind, hidden) -> {
                if (!hidden.isEmpty()) {
                    copy.put(kind, Collections.unmodifiableSet(hidden));
                }
            });
            ids = Collections.unmodifiableMap(copy);
        }

        public Set<ResourceLocation> of(ContentKind kind) {
            return ids.getOrDefault(kind, Collections.emptySet());
        }
    }

    /**
     * Content locked for the current stages whose locking stages enable {@code hideInJei}. Filled buckets follow
     * their fluid, so {@code catalog} maps each hidden fluid to its bucket item.
     */
    public synchronized Hidden hidden(ContentCatalog catalog) {
        Map<ContentKind, Set<ResourceLocation>> hidden = new EnumMap<>(ContentKind.class);
        for (ContentKind kind : ContentKind.values()) {
            if (kind.clientFlags().contains(Restriction.JEI)) {
                hidden.put(kind, computeFlagRestricted(
                        index.stages(kind), index.stages(kind, Restriction.JEI), stages));
            }
        }
        if (catalog != null) {
            for (ResourceLocation fluidId : hidden.get(ContentKind.FLUID)) {
                hidden.get(ContentKind.ITEM).addAll(catalog.bucketItemsForFluid(fluidId));
            }
        }
        return new Hidden(hidden);
    }

    /**
     * Matches {@link StageBook#isRestricted}: locked on the full defining set, and present in the
     * flag-filtered index (at least one defining stage enables that flag).
     */
    public static Set<ResourceLocation> computeFlagRestricted(
            Map<ResourceLocation, Set<ResourceLocation>> lockIndex,
            Map<ResourceLocation, Set<ResourceLocation>> flagIndex,
            Set<ResourceLocation> activeStages
    ) {
        Set<ResourceLocation> restricted = new LinkedHashSet<>();
        if (lockIndex == null || lockIndex.isEmpty() || flagIndex == null || flagIndex.isEmpty()) {
            return restricted;
        }
        Set<ResourceLocation> owned = activeStages == null ? Set.of() : activeStages;
        // The flag index only lists ids that are also in the lock index, and is usually the smaller one.
        for (ResourceLocation id : flagIndex.keySet()) {
            if (LockRules.isLocked(lockIndex.get(id), owned)) {
                restricted.add(id);
            }
        }
        return restricted;
    }
}
