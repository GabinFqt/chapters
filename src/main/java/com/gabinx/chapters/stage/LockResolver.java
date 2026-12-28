package com.gabinx.chapters.stage;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.LockRules;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageDefinition;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Server-side lock checks for a player, reading {@link EffectiveStages} and the live {@link StageManager} book.
 * <p>
 * Every check here answers "not locked" for a machine: see {@link #isMachine}.
 */
public final class LockResolver {
    private LockResolver() {
    }

    /** Item restriction, counting a filled bucket as restricted while its fluid is. */
    public static boolean isRestricted(ServerPlayer player, ItemStack stack, Restriction restriction) {
        if (stack.isEmpty() || restriction == null || isMachine(player)) {
            return false;
        }
        Item item = stack.getItem();
        StageBook book = StageManager.get().book();
        if (!book.isListed(ContentKind.ITEM, BuiltInRegistries.ITEM.getKey(item))
                && !book.isListed(ContentKind.FLUID, bucketFluidId(item))) {
            return false;
        }
        return isItemRestricted(item, EffectiveStages.view(player), restriction);
    }

    /** Same rule as {@link #isRestricted(ServerPlayer, ItemStack, Restriction)} with the player's stages already read. */
    public static boolean isItemRestricted(Item item, Set<ResourceLocation> owned, Restriction restriction) {
        return StageManager.get().book().isItemOrFluidBucketRestricted(
                BuiltInRegistries.ITEM.getKey(item), bucketFluidId(item), owned, restriction);
    }

    /**
     * Whether {@code player} may not use, wear or hit with {@code stack} ({@code preventUse}). Only the item's own lock
     * counts: what a filled bucket may do follows {@code preventTransfer} of its fluid. The client predicts from the
     * mirrored indices, like {@link #isFluidLocked}.
     */
    public static boolean isUseLocked(Player player, ItemStack stack) {
        if (player == null || stack.isEmpty()) {
            return false;
        }
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (player instanceof ServerPlayer serverPlayer) {
            StageBook book = StageManager.get().book();
            // Most items are in no stage: answer those before reading the player's stages.
            return book.index().stages(ContentKind.ITEM, Restriction.USE).containsKey(itemId)
                    && !isExemptFromActionLocks(player)
                    && book.isRestricted(ContentKind.ITEM, itemId, EffectiveStages.view(serverPlayer), Restriction.USE);
        }
        return player.level().isClientSide()
                && player.isLocalPlayer()
                && ClientStageIndices.stages(ContentKind.ITEM, Restriction.USE).containsKey(itemId)
                && !isExemptFromActionLocks(player)
                && LockRules.isLocked(ClientStageIndices.stages(ContentKind.ITEM).get(itemId), ClientStageCache.snapshot());
    }

    /**
     * Whether {@code player} is a fake player, which a machine acts through. No lock applies to it, whatever its kind:
     * it owns no stage, so a lock would still stop it after everybody has unlocked the content. Pipes, which act
     * without any player, are free for the same reason.
     */
    public static boolean isMachine(Player player) {
        return player.isFakePlayer();
    }

    /**
     * Players the use, equip and menu-click locks skip: machines, like for every other lock, and creative and
     * spectator players, who build and test the pack.
     */
    public static boolean isExemptFromActionLocks(Player player) {
        return isMachine(player) || player.isCreative() || player.isSpectator();
    }

    /** Fluid kind held by a filled bucket item, else {@code null}. */
    @Nullable
    public static ResourceLocation bucketFluidId(Item item) {
        if (!(item instanceof BucketItem bucket)) {
            return null;
        }
        Fluid filled = bucket.content;
        if (filled == null || filled == Fluids.EMPTY) {
            return null;
        }
        return StageDefinition.fluidKindRegistryKey(filled);
    }

    public static boolean isFluidRestricted(ServerPlayer player, FluidStack stack, Restriction restriction) {
        return stack != null
                && !stack.isEmpty()
                && isContentRestricted(
                        player, ContentKind.FLUID, StageDefinition.fluidKindRegistryKey(stack.getFluid()), restriction);
    }

    /**
     * Whether {@code player} may not move {@code fluid} in or out of a container ({@code preventTransfer}). The server
     * reads {@link EffectiveStages}; the client predicts from the mirrored {@link ClientStageIndices} /
     * {@link ClientStageCache} so a blocked bucket use does not visually succeed.
     */
    public static boolean isFluidLocked(Player player, Fluid fluid) {
        if (player == null || fluid == null || fluid == Fluids.EMPTY) {
            return false;
        }
        FluidStack stack = new FluidStack(fluid, 1000);
        if (stack.isEmpty()) {
            return false;
        }
        if (player instanceof ServerPlayer serverPlayer && !player.level().isClientSide()) {
            return isFluidRestricted(serverPlayer, stack, Restriction.TRANSFER);
        }
        if (player.level().isClientSide()) {
            return isFluidLockedClient(stack);
        }
        return false;
    }

    private static boolean isFluidLockedClient(FluidStack stack) {
        ResourceLocation kind = StageDefinition.fluidKindRegistryKey(stack.getFluid());
        if (kind == null) {
            return false;
        }
        Set<ResourceLocation> defining = ClientStageIndices.stages(ContentKind.FLUID).get(kind);
        if (!LockRules.isLocked(defining, ClientStageCache.snapshot())) {
            return false;
        }
        return ClientStageIndices.stages(ContentKind.FLUID, Restriction.TRANSFER).containsKey(kind);
    }

    public static boolean isChemicalRestricted(
            ServerPlayer player, ResourceLocation chemicalRegistryKey, Restriction restriction) {
        return isContentRestricted(player, ContentKind.CHEMICAL, chemicalRegistryKey, restriction);
    }

    public static boolean isRecipeRestricted(
            ServerPlayer player, ResourceLocation recipeHolderId, Restriction restriction) {
        return isContentRestricted(player, ContentKind.RECIPE, recipeHolderId, restriction);
    }

    public static boolean isDimensionRestricted(
            ServerPlayer player, ResourceLocation dimensionId, Restriction restriction) {
        return isContentRestricted(player, ContentKind.DIMENSION, dimensionId, restriction);
    }

    /** Most content is in no stage: that answer comes before the player's stages are read. */
    private static boolean isContentRestricted(
            ServerPlayer player, ContentKind kind, @Nullable ResourceLocation id, Restriction restriction) {
        StageBook book = StageManager.get().book();
        return restriction != null
                && book.isListed(kind, id)
                && !isMachine(player)
                && book.isRestricted(kind, id, EffectiveStages.view(player), restriction);
    }

    /** Stages of which any one unlocks the item, or empty when it is not locked for the player. */
    public static Set<ResourceLocation> stagesUnlockingItem(Player player, Item item) {
        if (player instanceof ServerPlayer serverPlayer) {
            StageManager stages = StageManager.get();
            return unlockingItem(
                    item, stages.itemStagesIndexView(), stages.fluidStagesIndexView(), lockedFor(serverPlayer));
        }
        return player.level().isClientSide() ? localStagesUnlockingItem(item) : Set.of();
    }

    /** Same as {@link #stagesUnlockingItem} for the local player of this client, from the mirrored indices. */
    public static Set<ResourceLocation> localStagesUnlockingItem(Item item) {
        return unlockingItem(
                item,
                ClientStageIndices.stages(ContentKind.ITEM),
                ClientStageIndices.stages(ContentKind.FLUID),
                ClientStageCache::isLocked);
    }

    /** Same as {@link #stagesUnlockingItem} for a fluid. */
    public static Set<ResourceLocation> stagesUnlockingFluid(Player player, Fluid fluid) {
        if (player instanceof ServerPlayer serverPlayer) {
            return unlocking(
                    StageManager.get().fluidStagesIndexView(),
                    StageDefinition.fluidKindRegistryKey(fluid),
                    lockedFor(serverPlayer));
        }
        return player.level().isClientSide() ? localStagesUnlockingFluid(fluid) : Set.of();
    }

    /** Same as {@link #localStagesUnlockingItem} for a fluid. */
    public static Set<ResourceLocation> localStagesUnlockingFluid(Fluid fluid) {
        return unlocking(
                ClientStageIndices.stages(ContentKind.FLUID),
                StageDefinition.fluidKindRegistryKey(fluid),
                ClientStageCache::isLocked);
    }

    /** Same as {@link #stagesUnlockingItem} for a recipe id, whatever its output is. */
    public static Set<ResourceLocation> stagesUnlockingRecipe(Player player, ResourceLocation recipeId) {
        if (player instanceof ServerPlayer serverPlayer) {
            return unlocking(StageManager.get().recipeStagesIndexView(), recipeId, lockedFor(serverPlayer));
        }
        return player.level().isClientSide()
                ? unlocking(ClientStageIndices.stages(ContentKind.RECIPE), recipeId, ClientStageCache::isLocked)
                : Set.of();
    }

    /** Same as {@link #stagesUnlockingItem} for a dimension. The dimension index is not mirrored on the client. */
    public static Set<ResourceLocation> stagesUnlockingDimension(ServerPlayer player, ResourceLocation dimensionId) {
        return unlocking(StageManager.get().dimensionStagesIndexView(), dimensionId, lockedFor(player));
    }

    /** Reads the player's stages only when asked, which is never for content that no stage lists. */
    private static Predicate<Set<ResourceLocation>> lockedFor(ServerPlayer player) {
        return defining -> !isMachine(player) && LockRules.isLocked(defining, EffectiveStages.view(player));
    }

    private static Set<ResourceLocation> unlockingItem(
            Item item,
            Map<ResourceLocation, Set<ResourceLocation>> items,
            Map<ResourceLocation, Set<ResourceLocation>> fluids,
            Predicate<Set<ResourceLocation>> locked) {
        Set<ResourceLocation> forItem = unlocking(items, BuiltInRegistries.ITEM.getKey(item), locked);
        return forItem.isEmpty() ? unlocking(fluids, bucketFluidId(item), locked) : forItem;
    }

    /** The indexed set itself when it locks: the indices hold immutable sets, safe to hand out. */
    private static Set<ResourceLocation> unlocking(
            Map<ResourceLocation, Set<ResourceLocation>> index,
            @Nullable ResourceLocation id,
            Predicate<Set<ResourceLocation>> locked) {
        Set<ResourceLocation> defining = id == null ? null : index.get(id);
        return defining != null && locked.test(defining) ? defining : Set.of();
    }
}
