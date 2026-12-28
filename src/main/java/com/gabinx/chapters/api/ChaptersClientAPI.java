package com.gabinx.chapters.api;

import com.gabinx.chapters.stage.ClientStageCache;
import com.gabinx.chapters.stage.LockResolver;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

import java.util.Set;

/**
 * Stages and locks of the local player, from the data the server sent. Same answers as the lock queries of
 * {@link ChaptersAPI} on the client, for code that has no player at hand, such as a recipe viewer that is loading.
 * <p>
 * Stable like {@link ChaptersAPI}. It touches no client class, so it can load on a dedicated server, where nothing is
 * ever locked and there are no stages. Until the server has sent its data, the answers are the same.
 */
public final class ChaptersClientAPI {
    private ChaptersClientAPI() {
    }

    /** A copy of the local player's stages. */
    public static Set<ResourceLocation> getStages() {
        return ClientStageCache.snapshot();
    }

    /** Stages of which any one unlocks the item, or empty when it is not locked. See {@link ChaptersAPI#getStagesUnlockingItem}. */
    public static Set<ResourceLocation> getLockingStages(Item item) {
        return LockResolver.localStagesUnlockingItem(item);
    }

    /** Same for a stack, whose components can be locked while other stacks of the item are free. */
    public static Set<ResourceLocation> getLockingStages(ItemStack stack) {
        return LockResolver.localStagesUnlockingItem(stack);
    }

    /** Stages of which any one unlocks the fluid, or empty when it is not locked. See {@link ChaptersAPI#getStagesUnlockingFluid}. */
    public static Set<ResourceLocation> getLockingStages(Fluid fluid) {
        return LockResolver.localStagesUnlockingFluid(fluid);
    }

    /** Whether the item is locked. A filled bucket is also locked while its fluid is. */
    public static boolean isLocked(Item item) {
        return !getLockingStages(item).isEmpty();
    }

    public static boolean isLocked(ItemStack stack) {
        return !getLockingStages(stack).isEmpty();
    }

    public static boolean isLocked(Fluid fluid) {
        return !getLockingStages(fluid).isEmpty();
    }
}
