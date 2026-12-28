package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

/**
 * Everything one lock check needs to know about one content id, so that it costs a single hash lookup. An id that is not
 * in the map of {@link StageBook} costs that lookup and nothing else.
 */
final class ContentLock {
    /** The stages that list the content, shared with {@link LockIndex}. Empty when only {@link #variants} are locked. */
    private final Set<ResourceLocation> stages;
    /** The same in an array, which is walked without an iterator. */
    private final ResourceLocation[] eachEnough;
    /** What at least one of the stages enables. */
    private final RestrictionFlags flags;
    /** Locks on some stacks of an item only. Empty for nearly every item. */
    private final List<ItemVariant> variants;

    ContentLock(Set<ResourceLocation> stages, RestrictionFlags flags, List<ItemVariant> variants) {
        this.stages = stages;
        this.eachEnough = stages instanceof StageGroups ? null : stages.toArray(ResourceLocation[]::new);
        this.flags = flags;
        this.variants = variants;
    }

    ContentLock with(List<ItemVariant> locks) {
        return new ContentLock(stages, flags, locks);
    }

    boolean isRestricted(Set<ResourceLocation> owned, Restriction restriction) {
        return flags.allows(restriction) && isLocked(owned);
    }

    /** Whether some player could be stopped by this flag, on the content or on some stacks of it. */
    boolean canRestrict(Restriction restriction) {
        if (!stages.isEmpty() && flags.allows(restriction)) {
            return true;
        }
        for (ItemVariant variant : variants) {
            if (variant.lock().flags().allows(restriction)) {
                return true;
            }
        }
        return false;
    }

    /** {@link LockRules#isLocked} without the iterator. */
    private boolean isLocked(Set<ResourceLocation> owned) {
        if (eachEnough == null) {
            return LockRules.isLocked(stages, owned);
        }
        if (owned != null) {
            for (ResourceLocation stage : eachEnough) {
                if (owned.contains(stage)) {
                    return false;
                }
            }
        }
        return eachEnough.length > 0;
    }

    boolean hasVariants() {
        return !variants.isEmpty();
    }

    boolean isVariantRestricted(ItemStack stack, Set<ResourceLocation> owned, Restriction restriction) {
        for (ItemVariant variant : variants) {
            if (variant.isRestricted(stack, owned, restriction)) {
                return true;
            }
        }
        return false;
    }

    List<ItemVariant> variants() {
        return variants;
    }
}
