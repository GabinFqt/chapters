package com.gabinx.chapters.logic;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Datapack + runtime stage definitions and the lock index built from them. Independent of the
 * {@link com.gabinx.chapters.stage.StageManager} so unit tests can own an instance.
 */
public final class StageBook {
    private final ContentCatalog catalog;
    private final Map<ResourceLocation, StageDefinition> datapackDefinitions = new LinkedHashMap<>();
    private final Map<ResourceLocation, StageDefinition> runtimeDefinitions = new LinkedHashMap<>();

    /** Everything built from the merged definitions. Swapped whole, so lock checks never take a lock. */
    private volatile Built built;

    /**
     * @param locks       by kind ordinal: content id → lock. A flat array, so a lookup costs one array read
     * @param locksItems  whether an item, a filled bucket or an enchantment has a lock. Kept, because every lit furnace asks
     * @param removesLoot whether some item, filled bucket, enchantment or structure has {@link Restriction#LOOT} on
     * @param hidesTrades whether some item, filled bucket or enchantment has {@link Restriction#TRADE} on
     * @param keepsOut    whether some structure has {@link Restriction#ENTER} on
     * @param grants      what gives stages
     * @param conflicts   for the report only
     */
    private record Built(
            Map<ResourceLocation, ContentLock>[] locks,
            LockIndex index,
            boolean locksItems,
            boolean removesLoot,
            boolean hidesTrades,
            boolean keepsOut,
            GrantIndex grants,
            List<FlagConflict> conflicts) {
        Map<ResourceLocation, ContentLock> locks(ContentKind kind) {
            return locks[kind.ordinal()];
        }
    }

    public StageBook(ContentCatalog catalog) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        rebuildLocked();
    }

    public ContentCatalog catalog() {
        return catalog;
    }

    public synchronized void replaceDatapack(Map<ResourceLocation, StageDefinition> next) {
        setDatapackLocked(next);
        rebuildLocked();
    }

    /** Adds these stages to those of the datapacks, or puts them in place of the ones with the same id. */
    public synchronized void updateDatapack(Map<ResourceLocation, StageDefinition> changed) {
        datapackDefinitions.putAll(changed);
        rebuildLocked();
    }

    /** Replaces both kinds of stages with a single rebuild. */
    public synchronized void replaceAll(
            Map<ResourceLocation, StageDefinition> datapack, Collection<StageDefinition> runtime) {
        setDatapackLocked(datapack);
        setRuntimeLocked(runtime);
        rebuildLocked();
    }

    private void setDatapackLocked(Map<ResourceLocation, StageDefinition> next) {
        datapackDefinitions.clear();
        if (next != null) {
            datapackDefinitions.putAll(next);
        }
    }

    private void setRuntimeLocked(Collection<StageDefinition> runtime) {
        runtimeDefinitions.clear();
        if (runtime != null) {
            for (StageDefinition definition : runtime) {
                runtimeDefinitions.put(definition.id(), definition);
            }
        }
    }

    /** How many stages come from scripts and mods. */
    public synchronized int runtimeCount() {
        return runtimeDefinitions.size();
    }

    public synchronized void setRuntimeDefinitions(Collection<StageDefinition> runtime) {
        setRuntimeLocked(runtime);
        rebuildLocked();
    }

    private void rebuildLocked() {
        Map<ResourceLocation, StageDefinition> merged = allDefinitionsLocked();
        ContentCatalog catalog = new MemoizedCatalog(this.catalog);

        ContentKind[] kinds = ContentKind.values();
        @SuppressWarnings({"unchecked", "rawtypes"})
        Map<ResourceLocation, ContentLock>[] locksByKind = new Map[kinds.length];
        LockIndex.Builder index = new LockIndex.Builder();
        List<FlagConflict> conflicts = new ArrayList<>();
        for (ContentKind kind : kinds) {
            LockCollector collected = new LockCollector(kind, catalog);
            merged.values().forEach(collected::add);
            locksByKind[kind.ordinal()] = collected.finish(index);
            conflicts.addAll(collected.conflicts());
        }
        boolean removesLoot = canRestrict(locksByKind[ContentKind.ITEM.ordinal()], Restriction.LOOT)
                || canRestrict(locksByKind[ContentKind.FLUID.ordinal()], Restriction.LOOT)
                || canRestrict(locksByKind[ContentKind.ENCHANTMENT.ordinal()], Restriction.LOOT)
                || canRestrict(locksByKind[ContentKind.STRUCTURE.ordinal()], Restriction.LOOT);
        boolean hidesTrades = canRestrict(locksByKind[ContentKind.ITEM.ordinal()], Restriction.TRADE)
                || canRestrict(locksByKind[ContentKind.FLUID.ordinal()], Restriction.TRADE)
                || canRestrict(locksByKind[ContentKind.ENCHANTMENT.ordinal()], Restriction.TRADE);
        boolean keepsOut = canRestrict(locksByKind[ContentKind.STRUCTURE.ordinal()], Restriction.ENTER);
        boolean locksItems = !locksByKind[ContentKind.ITEM.ordinal()].isEmpty()
                || !locksByKind[ContentKind.FLUID.ordinal()].isEmpty()
                || !locksByKind[ContentKind.ENCHANTMENT.ordinal()].isEmpty();
        built = new Built(locksByKind, index.build(), locksItems, removesLoot, hidesTrades, keepsOut,
                new GrantIndex(merged.values(), catalog), List.copyOf(conflicts));
    }

    private static boolean canRestrict(Map<ResourceLocation, ContentLock> locks, Restriction restriction) {
        return locks.values().stream().anyMatch(lock -> lock.canRestrict(restriction));
    }

    /** The stages of every locked id, by kind. What clients mirror. */
    public LockIndex index() {
        return built.index;
    }

    /** What gives stages, by the id of what a player does it with. */
    public GrantIndex grants() {
        return built.grants;
    }

    public synchronized Map<ResourceLocation, StageDefinition> allDefinitions() {
        return allDefinitionsLocked();
    }

    private Map<ResourceLocation, StageDefinition> allDefinitionsLocked() {
        Map<ResourceLocation, StageDefinition> merged = new LinkedHashMap<>(datapackDefinitions);
        merged.putAll(runtimeDefinitions);
        return merged;
    }

    /** Stages that say something else about the same content. */
    List<FlagConflict> flagConflicts() {
        return built.conflicts;
    }

    /** Stages that a file defines and that the other kind of definition, from a script or a mod, has changed. */
    synchronized Set<ResourceLocation> replacedFiles() {
        Set<ResourceLocation> replaced = new LinkedHashSet<>();
        datapackDefinitions.forEach((id, file) -> {
            StageDefinition runtime = runtimeDefinitions.get(id);
            if (runtime != null && !runtime.equals(file)) {
                replaced.add(id);
            }
        });
        return replaced;
    }

    public synchronized Optional<StageDefinition> get(ResourceLocation stageId) {
        StageDefinition runtime = runtimeDefinitions.get(stageId);
        if (runtime != null) {
            return Optional.of(runtime);
        }
        return Optional.ofNullable(datapackDefinitions.get(stageId));
    }

    /** The definition from the datapacks alone, even while a script replaces it. */
    public synchronized Optional<StageDefinition> getDatapack(ResourceLocation stageId) {
        return Optional.ofNullable(datapackDefinitions.get(stageId));
    }

    public synchronized Set<ResourceLocation> stageIds() {
        Set<ResourceLocation> ids = new LinkedHashSet<>(datapackDefinitions.keySet());
        ids.addAll(runtimeDefinitions.keySet());
        return ids;
    }

    /** Whether none of the player's stages opens {@code id}, whatever their flags. */
    public boolean isLocked(ContentKind kind, @Nullable ResourceLocation id, Set<ResourceLocation> ownedStages) {
        return id != null && LockRules.isLocked(index().stages(kind).get(id), ownedStages);
    }

    /**
     * Whether some stage lists {@code id}, or some stacks of it. Most content is in none: ask this before reading a
     * player's stages, which another mod may own.
     */
    public boolean isListed(ContentKind kind, @Nullable ResourceLocation id) {
        return id != null && built.locks(kind).containsKey(id);
    }

    /** Whether {@code id} is locked and one of its stages enables {@code restriction}. */
    public boolean isRestricted(
            ContentKind kind,
            @Nullable ResourceLocation id,
            Set<ResourceLocation> ownedStages,
            Restriction restriction) {
        return id != null && isRestricted(built.locks(kind).get(id), ownedStages, restriction);
    }

    /**
     * Item restriction including the filled-bucket rule: a bucket counts as restricted while its fluid is. Without the
     * stack, a lock on some stacks of the item does not count.
     *
     * @param bucketFluidId fluid kind held by the item when it is a filled bucket, else {@code null}
     */
    public boolean isItemOrFluidBucketRestricted(
            ResourceLocation itemId,
            @Nullable ResourceLocation bucketFluidId,
            Set<ResourceLocation> ownedStages,
            Restriction restriction) {
        return isStackRestricted(itemId, bucketFluidId, null, ownedStages, restriction);
    }

    /** Same for a stack, whose components can be locked. An item without such a lock costs nothing more. */
    public boolean isStackRestricted(
            ResourceLocation itemId,
            @Nullable ResourceLocation bucketFluidId,
            @Nullable ItemStack stack,
            Set<ResourceLocation> ownedStages,
            Restriction restriction) {
        Built current = built;
        ContentLock lock = current.locks(ContentKind.ITEM).get(itemId);
        if (lock != null && (lock.isRestricted(ownedStages, restriction)
                || stack != null && lock.isVariantRestricted(stack, ownedStages, restriction))) {
            return true;
        }
        return bucketFluidId != null
                        && isRestricted(current.locks(ContentKind.FLUID).get(bucketFluidId), ownedStages, restriction)
                || stack != null && restrictedEnchantment(current, stack, ownedStages, restriction) != null;
    }

    /** The lock of an enchantment on the stack, or {@code null}. One question when no enchantment is locked. */
    @Nullable
    private static ContentLock restrictedEnchantment(
            Built current, ItemStack stack, Set<ResourceLocation> ownedStages, Restriction restriction) {
        Map<ResourceLocation, ContentLock> locks = current.locks(ContentKind.ENCHANTMENT);
        if (locks.isEmpty()) {
            return null;
        }
        ResourceLocation id =
                StackEnchantments.first(stack, enchantment -> isRestricted(locks.get(enchantment), ownedStages, restriction));
        return id == null ? null : locks.get(id);
    }

    /** Whether an enchantment among these components is locked, whatever the item is. */
    boolean carriesRestricted(DataComponentMap components, Set<ResourceLocation> ownedStages, Restriction restriction) {
        Map<ResourceLocation, ContentLock> locks = built.locks(ContentKind.ENCHANTMENT);
        return StackEnchantments.first(
                components, enchantment -> isRestricted(locks.get(enchantment), ownedStages, restriction)) != null;
    }

    /** Whether some stage lists an enchantment of the stack. Like {@link #isListed}, before reading a player's stages. */
    public boolean carriesListed(ItemStack stack) {
        Map<ResourceLocation, ContentLock> locks = built.locks(ContentKind.ENCHANTMENT);
        return !locks.isEmpty() && StackEnchantments.first(stack, locks::containsKey) != null;
    }

    /** Whether any item has locks on some of its stacks. One question for a whole inventory, and nearly always no. */
    public boolean hasAnyVariants() {
        return !built.index().variants().isEmpty();
    }

    /** Whether the id of an item never tells the whole answer, because an enchantment on it can be locked. */
    boolean hasEnchantmentLocks() {
        return !hasNoLocks(ContentKind.ENCHANTMENT);
    }

    /** Whether some stacks of the item have a lock of their own, so that its id alone does not tell. */
    public boolean hasVariants(ResourceLocation itemId) {
        ContentLock lock = built.locks(ContentKind.ITEM).get(itemId);
        return lock != null && lock.hasVariants();
    }

    /** The locks on some stacks of the item. */
    public List<ItemVariant> variants(ResourceLocation itemId) {
        ContentLock lock = built.locks(ContentKind.ITEM).get(itemId);
        return lock == null ? List.of() : lock.variants();
    }

    /** True when no item, no fluid and no enchantment is gated, so inventory checks can stop early. */
    public boolean hasNoItemOrFluidLocks() {
        return !built.locksItems;
    }

    /** True when no lock can stop a craft, so the station checks can stop early. Fluids count for filled buckets. */
    public boolean hasNoCraftLocks() {
        return hasNoCraftLocks(built);
    }

    private static boolean hasNoCraftLocks(Built current) {
        return !current.locksItems && current.locks(ContentKind.RECIPE).isEmpty();
    }

    /** See {@link CraftGate#blocksStation}. Each lock is looked up once, for the question and for the crafter. */
    boolean blocksStation(
            @Nullable ResourceLocation recipeId,
            @Nullable ResourceLocation itemId,
            @Nullable ResourceLocation bucketFluidId,
            @Nullable ItemStack output,
            Supplier<Set<ResourceLocation>> crafterStages) {
        Built current = built;
        if (hasNoCraftLocks(current)) {
            return false;
        }
        ContentLock recipe = recipeId == null ? null : current.locks(ContentKind.RECIPE).get(recipeId);
        ContentLock item = itemId == null ? null : current.locks(ContentKind.ITEM).get(itemId);
        ContentLock fluid = itemId == null || bucketFluidId == null ? null : current.locks(ContentKind.FLUID).get(bucketFluidId);
        ItemStack enchanted = itemId == null || current.locks(ContentKind.ENCHANTMENT).isEmpty() ? null : output;
        if (recipe == null && item == null && fluid == null && enchanted == null
                || !refusesCraft(current, recipe, item, fluid, output, enchanted, Set.of())) {
            return false;
        }
        Set<ResourceLocation> owned = crafterStages.get();
        return owned != null && refusesCraft(current, recipe, item, fluid, output, enchanted, owned);
    }

    private static boolean refusesCraft(
            Built current,
            @Nullable ContentLock recipe,
            @Nullable ContentLock item,
            @Nullable ContentLock fluid,
            @Nullable ItemStack output,
            @Nullable ItemStack enchanted,
            Set<ResourceLocation> owned) {
        return isRestricted(item, owned, Restriction.STATION)
                || item != null && output != null && item.isVariantRestricted(output, owned, Restriction.STATION)
                || isRestricted(fluid, owned, Restriction.STATION)
                || isRestricted(recipe, owned, Restriction.STATION)
                || enchanted != null && restrictedEnchantment(current, enchanted, owned, Restriction.STATION) != null;
    }

    /** True when no lock takes anything out of loot, as in every pack that does not ask for it. */
    public boolean leavesLootAlone() {
        return !built.removesLoot;
    }

    /** True when no lock can hide a trade or a part of a barter, so that merchants keep their whole list. */
    public boolean leavesTradesAlone() {
        return !built.hidesTrades;
    }

    /** Whether some structure keeps players from walking in, as only a pack that asks for it has. */
    public boolean keepsPlayersOut() {
        return built.keepsOut;
    }

    /**
     * What a player gets in place of a stack for which {@link #isStackRestricted} is true, or {@code null} for nothing.
     * The lock that refuses the stack says it: the one on the item, then on such stacks, on the fluid in the bucket, and on
     * an enchantment.
     */
    @Nullable
    public ResourceLocation lootReplacement(
            ResourceLocation itemId,
            @Nullable ResourceLocation bucketFluidId,
            ItemStack stack,
            Set<ResourceLocation> ownedStages,
            Restriction restriction) {
        Built current = built;
        ContentLock lock = current.locks(ContentKind.ITEM).get(itemId);
        if (isRestricted(lock, ownedStages, restriction)) {
            return lock.lootReplacement();
        }
        ItemVariant variant = lock == null ? null : lock.restrictedVariant(stack, ownedStages, restriction);
        if (variant != null) {
            return variant.lock().lootReplacement();
        }
        ContentLock inBucket = bucketFluidId == null ? null : current.locks(ContentKind.FLUID).get(bucketFluidId);
        if (isRestricted(inBucket, ownedStages, restriction)) {
            return inBucket.lootReplacement();
        }
        ContentLock enchantment = restrictedEnchantment(current, stack, ownedStages, restriction);
        return enchantment == null ? null : enchantment.lootReplacement();
    }

    /** What the lock of this content gives in loot, whoever asks. {@code null} for nothing. */
    @Nullable
    public ResourceLocation lootReplacement(ContentKind kind, ResourceLocation id) {
        ContentLock lock = built.locks(kind).get(id);
        return lock == null ? null : lock.lootReplacement();
    }

    /** True when no stage lists anything of this kind, so that its handler can stop at once. */
    public boolean hasNoLocks(ContentKind kind) {
        return built.locks(kind).isEmpty();
    }

    /**
     * Whether a stage has something that only the running server can resolve: a dimension tag, the recipes of a mod, or
     * the components of an item.
     */
    public synchronized boolean needsRunningServer() {
        for (StageDefinition def : allDefinitionsLocked().values()) {
            if (def.grants().of(StageGrants.Trigger.DIMENSIONS).stream().anyMatch(entry -> entry.by() != ContentEntry.Selector.ID)) {
                return true;
            }
            for (ContentKind kind : ContentKind.values()) {
                for (ContentEntry entry : def.entries(kind).listed()) {
                    if (entry.options().components() != null
                            || kind.needsServer() && entry.by() != ContentEntry.Selector.ID) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Rebuilds every index from the current definitions, after the registries the catalog reads have changed. */
    public synchronized void rebuild() {
        rebuildLocked();
    }

    private static boolean isRestricted(
            @Nullable ContentLock lock, Set<ResourceLocation> ownedStages, Restriction restriction) {
        return lock != null && lock.isRestricted(ownedStages, restriction);
    }
}
