package com.gabinx.chapters.logic;

import com.mojang.serialization.DataResult;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Client-side mirror of owned stages + lock index; computes sets hidden from recipe viewers.
 */
public final class ClientStageView {
    private static final ResourceLocation ENCHANTED_BOOK = ResourceLocation.withDefaultNamespace("enchanted_book");

    private final Set<ResourceLocation> stages = new LinkedHashSet<>();
    private volatile LockIndex index = LockIndex.EMPTY;
    /** {@link LockIndex#variants()} of the index, read with the registries of this connection. */
    private volatile Map<ResourceLocation, List<ItemVariant>> variants = Map.of();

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

    /** {@link LockRules#stagesToGain} for the mirrored stages. */
    public synchronized Set<ResourceLocation> stagesToGain(Set<ResourceLocation> definingStages) {
        return LockRules.stagesToGain(definingStages, stages);
    }

    /** Without the locks on some stacks of an item, which need a reader. */
    public void replaceIndex(LockIndex next) {
        replaceIndex(next, components -> DataResult.error(() -> "no registries"));
    }

    /** @param reader reads {@link VariantLock#components()} */
    public synchronized void replaceIndex(
            LockIndex next, Function<String, DataResult<Predicate<ItemStack>>> reader) {
        index = next;
        variants = ItemVariant.readAll(next.variants(), reader);
    }

    /** The locks on some stacks of the item. */
    public List<ItemVariant> variants(ResourceLocation itemId) {
        return variants.getOrDefault(itemId, List.of());
    }

    /** Whether the stack has a lock of its own, next to that of its item, which is active for the mirrored stages. */
    public synchronized boolean isVariantRestricted(ResourceLocation itemId, ItemStack stack, Restriction restriction) {
        for (ItemVariant variant : variants(itemId)) {
            if (variant.isRestricted(stack, stages, restriction)) {
                return true;
            }
        }
        return false;
    }

    /** Whether the stack carries an enchantment whose lock is active for the mirrored stages and has this flag on. */
    public synchronized boolean carriesRestricted(ItemStack stack, Restriction restriction) {
        Map<ResourceLocation, Set<ResourceLocation>> locks = index.stages(ContentKind.ENCHANTMENT, restriction);
        return !locks.isEmpty() && StackEnchantments.first(stack, enchantment -> locks.containsKey(enchantment)
                && LockRules.isLocked(index.stages(ContentKind.ENCHANTMENT).get(enchantment), stages)) != null;
    }

    public LockIndex index() {
        return index;
    }

    /**
     * What the recipe viewer hides for the current stages: one consistent snapshot of stages and index. Kinds with
     * nothing to hide are left out, so two of them are equal when they hide the same content.
     *
     * @param variants item id → the stacks of it to hide, for items that are not hidden as a whole. See {@link #hides}
     */
    public record Hidden(Map<ContentKind, Set<ResourceLocation>> ids, Map<ResourceLocation, List<ItemVariant>> variants) {
        public static final Hidden NOTHING = new Hidden(Map.of());

        public Hidden {
            Map<ContentKind, Set<ResourceLocation>> copy = new LinkedHashMap<>();
            ids.forEach((kind, hidden) -> {
                if (!hidden.isEmpty()) {
                    copy.put(kind, Collections.unmodifiableSet(hidden));
                }
            });
            ids = Collections.unmodifiableMap(copy);
            variants = Collections.unmodifiableMap(variants);
        }

        public Hidden(Map<ContentKind, Set<ResourceLocation>> ids) {
            this(ids, Map.of());
        }

        /** Whether this stack is hidden, by its item or by its components. */
        public boolean hides(ItemStack stack) {
            if (ids.isEmpty() && variants.isEmpty()) {
                return false;
            }
            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
            return of(ContentKind.ITEM).contains(itemId) || hidesVariant(itemId, stack);
        }

        /** Whether this stack is hidden by its components. Costs nothing when no such lock is active. */
        public boolean hidesVariant(ResourceLocation itemId, ItemStack stack) {
            if (variants.isEmpty()) {
                return false;
            }
            for (ItemVariant variant : variants.getOrDefault(itemId, List.of())) {
                if (variant.matches().test(stack)) {
                    return true;
                }
            }
            return false;
        }

        public Set<ResourceLocation> of(ContentKind kind) {
            return ids.getOrDefault(kind, Collections.emptySet());
        }
    }

    /**
     * Content locked for the current stages whose locking stages enable {@code hideInViewers}. Filled buckets follow
     * their fluid, so {@code catalog} maps each hidden fluid to its bucket item.
     */
    public synchronized Hidden hidden(ContentCatalog catalog) {
        Map<ContentKind, Set<ResourceLocation>> hidden = new LinkedHashMap<>();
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
        Map<ResourceLocation, List<ItemVariant>> hiddenVariants = new LinkedHashMap<>();
        variants.forEach((itemId, locks) -> {
            List<ItemVariant> active = locks.stream()
                    .filter(variant -> variant.lock().flags().allows(Restriction.JEI)
                            && LockRules.isLocked(variant.lock().stages(), stages))
                    .toList();
            if (!active.isEmpty() && !hidden.get(ContentKind.ITEM).contains(itemId)) {
                hiddenVariants.put(itemId, new ArrayList<>(active));
            }
        });
        if (!hidden.get(ContentKind.ITEM).contains(ENCHANTED_BOOK)) {
            for (ResourceLocation enchantment : hidden.get(ContentKind.ENCHANTMENT)) {
                hiddenVariants.computeIfAbsent(ENCHANTED_BOOK, book -> new ArrayList<>())
                        .add(bookOf(enchantment, index.stages(ContentKind.ENCHANTMENT).get(enchantment)));
            }
        }
        return new Hidden(hidden, hiddenVariants);
    }

    /** Viewers list one book for each enchantment. To them a locked enchantment is a lock on these books. */
    private static ItemVariant bookOf(ResourceLocation enchantment, Set<ResourceLocation> stages) {
        return new ItemVariant(
                new VariantLock(enchantment.toString(), stages, RestrictionFlags.ALL),
                stack -> StackEnchantments.first(stack, enchantment::equals) != null);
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
