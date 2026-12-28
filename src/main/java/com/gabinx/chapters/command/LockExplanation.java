package com.gabinx.chapters.command;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Why something is locked, or is not.
 *
 * @param stages every stage that lists it, and whether the player has that stage
 * @param stops  the flags that are on for it while it is locked, without those that mean nothing for its kind
 */
record LockExplanation(
        ContentKind kind, ResourceLocation id, SortedMap<ResourceLocation, Boolean> stages, List<Restriction> stops) {

    static LockExplanation of(StageBook book, ContentKind kind, ResourceLocation id, Set<ResourceLocation> owned) {
        SortedMap<ResourceLocation, Boolean> stages = new TreeMap<>();
        for (ResourceLocation stage : book.index().stages(kind).getOrDefault(id, Set.of())) {
            stages.put(stage, owned.contains(stage));
        }
        Set<Restriction> relevant = relevantFor(kind);
        // Asked for a player without any stage: these are the flags of the lock itself.
        List<Restriction> stops = Arrays.stream(Restriction.values())
                .filter(flag -> relevant.contains(flag) && book.isRestricted(kind, id, Set.of(), flag))
                .toList();
        return new LockExplanation(kind, id, stages, stops);
    }

    boolean isListed() {
        return !stages.isEmpty();
    }

    boolean isLocked() {
        return isListed() && !stages.containsValue(true);
    }

    /** The table "Which flags actually run" of the wiki. A kind that is not in it, of another mod, shows all of its flags. */
    private static final Map<ContentKind, Set<Restriction>> RELEVANT = Map.of(
            ContentKind.ITEM, EnumSet.of(Restriction.PICKUP, Restriction.INVENTORY, Restriction.USE, Restriction.CRAFT,
                    Restriction.STATION, Restriction.JEI),
            ContentKind.FLUID, EnumSet.of(Restriction.TRANSFER, Restriction.INVENTORY, Restriction.JEI),
            ContentKind.CHEMICAL, EnumSet.of(Restriction.TRANSFER, Restriction.JEI),
            ContentKind.RECIPE, EnumSet.of(Restriction.CRAFT, Restriction.STATION, Restriction.JEI),
            ContentKind.DIMENSION, EnumSet.of(Restriction.TRAVEL));

    private static Set<Restriction> relevantFor(ContentKind kind) {
        return RELEVANT.getOrDefault(kind, EnumSet.allOf(Restriction.class));
    }
}
