package com.gabinx.chapters.stage;

import com.gabinx.chapters.compat.ftb.EffectiveStages;
import com.gabinx.chapters.logic.LockRules;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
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

import java.util.Set;

/**
 * Server-side lock checks for a player, reading {@link EffectiveStages} and the live {@link StageManager} book.
 */
public final class LockResolver {
    private LockResolver() {
    }

    /** Item restriction, counting a filled bucket as restricted while its fluid is. */
    public static boolean isRestricted(ServerPlayer player, ItemStack stack, Restriction restriction) {
        if (stack.isEmpty() || restriction == null) {
            return false;
        }
        return isItemRestricted(stack.getItem(), EffectiveStages.view(player), restriction);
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
            return book.itemUseStagesIndexView().containsKey(itemId)
                    && !isExemptFromActionLocks(player)
                    && book.isItemRestricted(itemId, EffectiveStages.view(serverPlayer), Restriction.USE);
        }
        return player.level().isClientSide()
                && player.isLocalPlayer()
                && ClientStageIndices.itemUseView().containsKey(itemId)
                && !isExemptFromActionLocks(player)
                && LockRules.isLocked(ClientStageIndices.itemsView().get(itemId), ClientStageCache.snapshot());
    }

    /**
     * Players the use, equip and menu-click locks skip. Creative and spectator players build and test the pack. A fake
     * player is a machine: it owns no stage, so a lock would still stop it after its owner has unlocked the item.
     */
    public static boolean isExemptFromActionLocks(Player player) {
        return player.isCreative() || player.isSpectator() || player.isFakePlayer();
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
        if (stack == null || stack.isEmpty() || restriction == null) {
            return false;
        }
        ResourceLocation kind = StageDefinition.fluidKindRegistryKey(stack.getFluid());
        return StageManager.get().book().isFluidRestricted(kind, EffectiveStages.view(player), restriction);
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
        Set<ResourceLocation> defining = ClientStageIndices.fluidsView().get(kind);
        if (!LockRules.isLocked(defining, ClientStageCache.snapshot())) {
            return false;
        }
        return ClientStageIndices.fluidTransferView().containsKey(kind);
    }

    public static boolean isChemicalRestricted(
            ServerPlayer player, ResourceLocation chemicalRegistryKey, Restriction restriction) {
        if (chemicalRegistryKey == null || restriction == null) {
            return false;
        }
        return StageManager.get()
                .book()
                .isChemicalRestricted(chemicalRegistryKey, EffectiveStages.view(player), restriction);
    }

    public static boolean isRecipeRestricted(
            ServerPlayer player, ResourceLocation recipeHolderId, Restriction restriction) {
        if (recipeHolderId == null || restriction == null) {
            return false;
        }
        return StageManager.get()
                .book()
                .isRecipeRestricted(recipeHolderId, EffectiveStages.view(player), restriction);
    }

    public static boolean isDimensionRestricted(
            ServerPlayer player, ResourceLocation dimensionId, Restriction restriction) {
        if (dimensionId == null || restriction == null) {
            return false;
        }
        return StageManager.get()
                .book()
                .isDimensionRestricted(dimensionId, EffectiveStages.view(player), restriction);
    }

    /** Stages of which any one unlocks the item, or empty when it is not locked for the player. */
    public static Set<ResourceLocation> stagesUnlockingItem(Player player, Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        Set<ResourceLocation> forItem = onServer(player)
                ? unlocking(player, StageManager.get().itemStagesIndexView().get(id))
                : unlocking(player, ClientStageIndices.itemsView().get(id));
        if (!forItem.isEmpty()) {
            return forItem;
        }
        ResourceLocation bucketFluid = bucketFluidId(item);
        return bucketFluid == null ? Set.of() : stagesUnlockingFluidKind(player, bucketFluid);
    }

    /** Same as {@link #stagesUnlockingItem} for a fluid. */
    public static Set<ResourceLocation> stagesUnlockingFluid(Player player, Fluid fluid) {
        return stagesUnlockingFluidKind(player, StageDefinition.fluidKindRegistryKey(fluid));
    }

    private static Set<ResourceLocation> stagesUnlockingFluidKind(Player player, @Nullable ResourceLocation kind) {
        if (kind == null) {
            return Set.of();
        }
        return onServer(player)
                ? unlocking(player, StageManager.get().fluidStagesIndexView().get(kind))
                : unlocking(player, ClientStageIndices.fluidsView().get(kind));
    }

    /** Same as {@link #stagesUnlockingItem} for a recipe id, whatever its output is. */
    public static Set<ResourceLocation> stagesUnlockingRecipe(Player player, ResourceLocation recipeId) {
        return onServer(player)
                ? unlocking(player, StageManager.get().recipeStagesIndexView().get(recipeId))
                : unlocking(player, ClientStageIndices.recipesView().get(recipeId));
    }

    /** Same as {@link #stagesUnlockingItem} for a dimension. The dimension index is not mirrored on the client. */
    public static Set<ResourceLocation> stagesUnlockingDimension(ServerPlayer player, ResourceLocation dimensionId) {
        return unlocking(player, StageManager.get().dimensionStagesIndexView().get(dimensionId));
    }

    private static boolean onServer(Player player) {
        return player instanceof ServerPlayer;
    }

    /** {@code defining} itself when the player owns none of it: the indices hold immutable sets, safe to hand out. */
    private static Set<ResourceLocation> unlocking(Player player, @Nullable Set<ResourceLocation> defining) {
        if (defining == null) {
            return Set.of();
        }
        boolean locked = player instanceof ServerPlayer serverPlayer
                ? LockRules.isLocked(defining, EffectiveStages.view(serverPlayer))
                : player.level().isClientSide() && ClientStageCache.isLocked(defining);
        return locked ? defining : Set.of();
    }
}
