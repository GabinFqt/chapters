package com.gabinx.chapters.stage;

import com.gabinx.chapters.logic.BlockLock;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.ItemVariant;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;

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
        return isItemRestricted(stack, EffectiveStages.view(player), restriction);
    }

    /** Same rule as {@link #isRestricted(ServerPlayer, ItemStack, Restriction)} with the player's stages already read. */
    public static boolean isItemRestricted(ItemStack stack, Set<ResourceLocation> owned, Restriction restriction) {
        Item item = stack.getItem();
        return StageManager.get().book().isStackRestricted(
                BuiltInRegistries.ITEM.getKey(item), bucketFluidId(item), stack, owned, restriction);
    }

    /** Without the stack, a lock on some stacks of the item does not count. */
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
            return book.isListed(ContentKind.ITEM, itemId)
                    && !isFree(player)
                    && book.isStackRestricted(
                            itemId, null, stack, EffectiveStages.view(serverPlayer), Restriction.USE);
        }
        return player.level().isClientSide()
                && player.isLocalPlayer()
                && !isFree(player)
                && (isBlockedLocally(ContentKind.ITEM, itemId, Restriction.USE)
                        || ClientStageIndices.isVariantRestricted(itemId, stack, Restriction.USE));
    }

    /**
     * Whether {@code player} is a fake player, which a machine acts through, and nobody knows whom it works for. No lock
     * applies to it, whatever its kind: it owns no stage, so a lock would still stop it after everybody has unlocked the
     * content. Pipes, which act without any player, are free for the same reason. With a known owner it is judged by
     * their stages, whatever their game mode: see {@link FakePlayers}.
     */
    public static boolean isMachine(Player player) {
        return player.isFakePlayer() && FakePlayers.stagesBehind(player) == null;
    }

    /**
     * Whether no lock stops {@code player}. One rule for all of them, so that nobody has to remember which lock follows
     * which:
     * <ul>
     * <li>A player in <b>creative or spectator mode</b> builds and tests the pack. Nothing is refused to them: not
     * holding, using, wearing, picking up, crafting, moving fluids and chemicals, or travelling. Back in survival,
     * every lock holds again, and the inventory check throws out what they may not hold within a second.</li>
     * <li>A <b>fake player</b> is a machine: see {@link #isMachine}.</li>
     * </ul>
     * Every hook and handler that has a player asks this, on the client too, where the use of an item is predicted. Two
     * things look at stages and not at the game mode: what JEI and EMI hide, and a machine that follows its owner.
     */
    public static boolean isFree(Player player) {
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
        if (player == null || fluid == null || fluid == Fluids.EMPTY || isFree(player)) {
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
        return isBlockedLocally(ContentKind.FLUID, kind, Restriction.TRANSFER);
    }

    /** The same answer as on the server, for a flag that the kind sends to clients. */
    private static boolean isBlockedLocally(ContentKind kind, ResourceLocation id, Restriction restriction) {
        return ClientStageIndices.stages(kind, restriction).containsKey(id)
                && ClientStageCache.isLocked(ClientStageIndices.stages(kind).get(id));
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

    /** For content of any kind, on both sides. On a client only for the flags the kind sends there. */
    public static boolean isBlocked(Player player, ContentKind kind, ResourceLocation id, Restriction restriction) {
        if (isFree(player)) {
            return false;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            return isContentRestricted(serverPlayer, kind, id, restriction);
        }
        return player.level().isClientSide()
                && kind.clientFlags().contains(restriction)
                && isBlockedLocally(kind, id, restriction);
    }

    /** Whether any stage locks something of this kind, for the side of {@code player}. */
    public static boolean hasLocks(Player player, ContentKind kind) {
        return !(player instanceof ServerPlayer
                ? StageManager.get().book().index().stages(kind)
                : ClientStageIndices.stages(kind)).isEmpty();
    }

    /** Whether {@code player} may not do this to {@code block}. The client predicts it from the mirrored indices. */
    public static boolean isBlockLocked(Player player, Block block, Restriction restriction) {
        if (isFree(player)) {
            return false;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            return BlockLock.isRestricted(
                    StageManager.get().book(), block, () -> EffectiveStages.view(serverPlayer), restriction);
        }
        if (!player.level().isClientSide()) {
            return false;
        }
        Block itemForm = BlockLock.itemForm(block);
        return isBlockedLocally(ContentKind.BLOCK, BuiltInRegistries.BLOCK.getKey(block), restriction)
                || itemForm != block
                        && isBlockedLocally(ContentKind.BLOCK, BuiltInRegistries.BLOCK.getKey(itemForm), restriction);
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
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
        Set<ResourceLocation> forItem = stagesUnlocking(player, ContentKind.ITEM, itemId);
        ResourceLocation fluidId = forItem.isEmpty() ? bucketFluidId(item) : null;
        return fluidId == null ? forItem : stagesUnlocking(player, ContentKind.FLUID, fluidId);
    }

    /** Same for a stack: when its item is free, the first lock on such stacks counts. */
    public static Set<ResourceLocation> stagesUnlockingItem(Player player, ItemStack stack) {
        Set<ResourceLocation> forItem = stagesUnlockingItem(player, stack.getItem());
        if (!forItem.isEmpty()) {
            return forItem;
        }
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (player instanceof ServerPlayer serverPlayer) {
            return ofVariants(StageManager.get().book().variants(itemId), stack, toGain(serverPlayer));
        }
        return player.level().isClientSide() ? localStagesOfVariants(itemId, stack) : Set.of();
    }

    /** Same as {@link #stagesUnlockingItem} for the local player of this client, from the mirrored indices. */
    public static Set<ResourceLocation> localStagesUnlockingItem(Item item) {
        Set<ResourceLocation> forItem = localStagesUnlocking(ContentKind.ITEM, BuiltInRegistries.ITEM.getKey(item));
        return forItem.isEmpty() ? localStagesUnlocking(ContentKind.FLUID, bucketFluidId(item)) : forItem;
    }

    public static Set<ResourceLocation> localStagesUnlockingItem(ItemStack stack) {
        Set<ResourceLocation> forItem = localStagesUnlockingItem(stack.getItem());
        return forItem.isEmpty()
                ? localStagesOfVariants(BuiltInRegistries.ITEM.getKey(stack.getItem()), stack)
                : forItem;
    }

    private static Set<ResourceLocation> localStagesOfVariants(ResourceLocation itemId, ItemStack stack) {
        return ofVariants(ClientStageIndices.variants(itemId), stack, ClientStageCache::stagesToGain);
    }

    private static Set<ResourceLocation> ofVariants(
            List<ItemVariant> variants, ItemStack stack, UnaryOperator<Set<ResourceLocation>> toGain) {
        for (ItemVariant variant : variants) {
            Set<ResourceLocation> stages = toGain.apply(variant.lock().stages());
            if (!stages.isEmpty() && variant.matches().test(stack)) {
                return stages;
            }
        }
        return Set.of();
    }

    /** Same as {@link #stagesUnlockingItem} for a fluid. */
    public static Set<ResourceLocation> stagesUnlockingFluid(Player player, Fluid fluid) {
        return stagesUnlocking(player, ContentKind.FLUID, StageDefinition.fluidKindRegistryKey(fluid));
    }

    /** Same as {@link #localStagesUnlockingItem} for a fluid. */
    public static Set<ResourceLocation> localStagesUnlockingFluid(Fluid fluid) {
        return localStagesUnlocking(ContentKind.FLUID, StageDefinition.fluidKindRegistryKey(fluid));
    }

    /** Same as {@link #stagesUnlockingItem} for a recipe id, whatever its output is. */
    public static Set<ResourceLocation> stagesUnlockingRecipe(Player player, ResourceLocation recipeId) {
        return stagesUnlocking(player, ContentKind.RECIPE, recipeId);
    }

    /** Same as {@link #stagesUnlockingItem} for a dimension. The dimension index is not mirrored on the client. */
    public static Set<ResourceLocation> stagesUnlockingDimension(ServerPlayer player, ResourceLocation dimensionId) {
        return stagesUnlocking(player, ContentKind.DIMENSION, dimensionId);
    }

    /** Same as {@link #stagesUnlockingItem} for a block in the world, on both sides. */
    public static Set<ResourceLocation> stagesUnlockingBlock(Player player, Block block) {
        return ofBlock(block, id -> stagesUnlocking(player, ContentKind.BLOCK, id));
    }

    /** Same as {@link #localStagesUnlockingItem} for a block in the world. */
    public static Set<ResourceLocation> localStagesUnlockingBlock(Block block) {
        return ofBlock(block, id -> localStagesUnlocking(ContentKind.BLOCK, id));
    }

    private static Set<ResourceLocation> ofBlock(Block block, Function<ResourceLocation, Set<ResourceLocation>> stagesOf) {
        Set<ResourceLocation> own = stagesOf.apply(BuiltInRegistries.BLOCK.getKey(block));
        Block itemForm = BlockLock.itemForm(block);
        return own.isEmpty() && itemForm != block ? stagesOf.apply(BuiltInRegistries.BLOCK.getKey(itemForm)) : own;
    }

    /** Same as {@link #stagesUnlockingItem} for content of any kind. A client knows the kinds that are sent there. */
    public static Set<ResourceLocation> stagesUnlocking(Player player, ContentKind kind, ResourceLocation id) {
        if (player instanceof ServerPlayer serverPlayer) {
            return unlocking(StageManager.get().book().index().stages(kind), id, toGain(serverPlayer));
        }
        return player.level().isClientSide() ? localStagesUnlocking(kind, id) : Set.of();
    }

    private static Set<ResourceLocation> localStagesUnlocking(ContentKind kind, @Nullable ResourceLocation id) {
        return unlocking(ClientStageIndices.stages(kind), id, ClientStageCache::stagesToGain);
    }

    /** Reads the player's stages only when asked, which is never for content that no stage lists. */
    private static UnaryOperator<Set<ResourceLocation>> toGain(ServerPlayer player) {
        return defining -> isMachine(player)
                ? Set.of()
                : LockRules.stagesToGain(defining, EffectiveStages.view(player));
    }

    /** Mostly the indexed set itself: the indices hold immutable sets, safe to hand out. */
    private static Set<ResourceLocation> unlocking(
            Map<ResourceLocation, Set<ResourceLocation>> index,
            @Nullable ResourceLocation id,
            UnaryOperator<Set<ResourceLocation>> toGain) {
        Set<ResourceLocation> defining = id == null ? null : index.get(id);
        return defining == null ? Set.of() : toGain.apply(defining);
    }
}
