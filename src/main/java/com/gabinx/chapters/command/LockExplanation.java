package com.gabinx.chapters.command;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.LockRules;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageGroups;
import com.gabinx.chapters.logic.VariantLock;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * Why something is locked, or is not.
 *
 * @param stages     every stage that lists it, and whether the player has that stage
 * @param with       for the stages that open it only next to others: those others, and whether the player has them
 * @param isLocked   whether nothing the player has opens it
 * @param stops      the flags that are on for it while it is locked, without those that mean nothing for its kind
 * @param components which stacks of the item it is about, or {@code null} for all of them
 * @param lootReplacement the item that loot gives in its place, or {@code null}
 */
record LockExplanation(
        ContentKind kind,
        ResourceLocation id,
        SortedMap<ResourceLocation, Boolean> stages,
        SortedMap<ResourceLocation, SortedMap<ResourceLocation, Boolean>> with,
        boolean isLocked,
        List<Restriction> stops,
        @Nullable String components,
        @Nullable ResourceLocation lootReplacement) {

    /** The table "Which flags actually run" of the wiki. A kind that is not in it, of another mod, shows all of its flags. */
    private static final Map<ContentKind, Set<Restriction>> RELEVANT = Map.of(
            ContentKind.ITEM, EnumSet.of(Restriction.PICKUP, Restriction.INVENTORY, Restriction.USE, Restriction.CRAFT,
                    Restriction.STATION, Restriction.JEI, Restriction.LOOT, Restriction.TRADE),
            ContentKind.FLUID, EnumSet.of(Restriction.TRANSFER, Restriction.INVENTORY, Restriction.JEI, Restriction.LOOT,
                    Restriction.TRADE),
            ContentKind.CHEMICAL, EnumSet.of(Restriction.TRANSFER, Restriction.JEI),
            ContentKind.RECIPE, EnumSet.of(Restriction.CRAFT, Restriction.STATION, Restriction.JEI),
            ContentKind.DIMENSION, EnumSet.of(Restriction.TRAVEL),
            ContentKind.ENTITY, EnumSet.of(Restriction.ATTACK, Restriction.INTERACT, Restriction.SPAWN),
            ContentKind.BLOCK, EnumSet.of(Restriction.PLACE, Restriction.BREAK, Restriction.INTERACT),
            ContentKind.SCREEN, EnumSet.of(Restriction.OPEN),
            ContentKind.STRUCTURE, EnumSet.of(Restriction.PLACE, Restriction.BREAK, Restriction.INTERACT, Restriction.OPEN,
                    Restriction.LOOT, Restriction.ENTER),
            ContentKind.ENCHANTMENT, EnumSet.of(Restriction.PICKUP, Restriction.INVENTORY, Restriction.USE, Restriction.CRAFT,
                    Restriction.STATION, Restriction.JEI, Restriction.LOOT, Restriction.TRADE));

    static LockExplanation of(StageBook book, ContentKind kind, ResourceLocation id, Set<ResourceLocation> owned) {
        // Asked for a player without any stage: these are the flags of the lock itself.
        return of(kind, id, book.index().stages(kind).getOrDefault(id, Set.of()), owned,
                flag -> book.isRestricted(kind, id, Set.of(), flag), null, book.lootReplacement(kind, id));
    }

    /** A lock on some stacks of an item. */
    static LockExplanation of(ResourceLocation item, VariantLock lock, Set<ResourceLocation> owned) {
        return of(ContentKind.ITEM, item, lock.stages(), owned, lock.flags()::allows, lock.components(),
                lock.lootReplacement());
    }

    private static LockExplanation of(
            ContentKind kind,
            ResourceLocation id,
            Set<ResourceLocation> defining,
            Set<ResourceLocation> owned,
            Predicate<Restriction> isOn,
            @Nullable String components,
            @Nullable ResourceLocation lootReplacement) {
        SortedMap<ResourceLocation, SortedMap<ResourceLocation, Boolean>> with = new TreeMap<>();
        if (defining instanceof StageGroups groups) {
            for (ResourceLocation stage : groups) {
                if (!groups.with(stage).isEmpty()) {
                    with.put(stage, owns(groups.with(stage), owned));
                }
            }
        }
        Set<Restriction> relevant = RELEVANT.getOrDefault(kind, EnumSet.allOf(Restriction.class));
        List<Restriction> stops = Arrays.stream(Restriction.values())
                .filter(flag -> relevant.contains(flag) && isOn.test(flag))
                .toList();
        return new LockExplanation(
                kind, id, owns(defining, owned), with, LockRules.isLocked(defining, owned), stops, components,
                lootReplacement);
    }

    private static SortedMap<ResourceLocation, Boolean> owns(Set<ResourceLocation> stages, Set<ResourceLocation> owned) {
        SortedMap<ResourceLocation, Boolean> answers = new TreeMap<>();
        stages.forEach(stage -> answers.put(stage, owned.contains(stage)));
        return answers;
    }

    boolean isListed() {
        return !stages.isEmpty();
    }
}
