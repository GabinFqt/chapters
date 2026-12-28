package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Set;

/**
 * Shared lock predicate: a subject is locked when its defining stages are non-empty and the
 * player owns none of them. Owning any one defining stage unlocks, unless it is listed {@code withStages}: then the
 * player needs those as well.
 */
public final class LockRules {
    private LockRules() {
    }

    public static boolean isLocked(Set<ResourceLocation> definingStages, Set<ResourceLocation> ownedStages) {
        if (definingStages == null || definingStages.isEmpty()) {
            return false;
        }
        if (ownedStages == null || ownedStages.isEmpty()) {
            return true;
        }
        if (definingStages instanceof StageGroups groups) {
            return groups.isLockedFor(ownedStages);
        }
        for (ResourceLocation stageId : definingStages) {
            if (ownedStages.contains(stageId)) {
                return false;
            }
        }
        return true;
    }

    /**
     * What to tell a player who meets locked content: the stages that list it, or for groups of stages those the player
     * still lacks. Empty when the content is not locked for them.
     */
    public static Set<ResourceLocation> stagesToGain(
            Set<ResourceLocation> definingStages, Set<ResourceLocation> ownedStages) {
        if (!isLocked(definingStages, ownedStages)) {
            return Set.of();
        }
        return definingStages instanceof StageGroups groups
                ? groups.missing(ownedStages == null ? Set.of() : ownedStages)
                : definingStages;
    }

    /**
     * Each group of stages that opens the content, one stage in most of them. Empty for content in no stage. For the
     * answer of {@link #stagesToGain}, what each group still takes.
     */
    public static List<Set<ResourceLocation>> waysToUnlock(Set<ResourceLocation> definingStages) {
        return definingStages == null ? List.of() : StageGroups.groups(definingStages);
    }
}
