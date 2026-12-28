package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.function.Supplier;

/**
 * Whether a crafting result slot should be cleared / a craft should be undone.
 */
public final class CraftGate {
    private CraftGate() {
    }

    public static boolean shouldBlock(boolean outputItemLocked, boolean recipeLocked) {
        return outputItemLocked || recipeLocked;
    }

    /**
     * Whether a station (smithing table, stonecutter, furnace, Crafter) must refuse a craft. The crafter's stages are
     * only read once some stage is known to lock this craft, so free recipes cost two or three hash lookups.
     *
     * @param itemId        output item, {@code null} when the recipe has no fixed output
     * @param crafterStages gives {@code null} when nobody knows who crafts: the craft is then allowed, because a
     *                      refusal could stop the machine of a player who owns the stage
     */
    public static boolean blocksStation(
            StageBook book,
            ResourceLocation recipeId,
            @Nullable ResourceLocation itemId,
            @Nullable ResourceLocation bucketFluidId,
            Supplier<Set<ResourceLocation>> crafterStages
    ) {
        if (book.hasNoCraftLocks() || !isStationLocked(book, recipeId, itemId, bucketFluidId, Set.of())) {
            return false;
        }
        Set<ResourceLocation> owned = crafterStages.get();
        return owned != null && isStationLocked(book, recipeId, itemId, bucketFluidId, owned);
    }

    private static boolean isStationLocked(
            StageBook book,
            ResourceLocation recipeId,
            @Nullable ResourceLocation itemId,
            @Nullable ResourceLocation bucketFluidId,
            Set<ResourceLocation> owned
    ) {
        boolean outputLocked = itemId != null
                && book.isItemOrFluidBucketRestricted(itemId, bucketFluidId, owned, Restriction.STATION);
        return shouldBlock(outputLocked, !outputLocked
                && book.isRestricted(ContentKind.RECIPE, recipeId, owned, Restriction.STATION));
    }
}
