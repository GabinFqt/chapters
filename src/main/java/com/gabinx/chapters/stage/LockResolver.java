package com.gabinx.chapters.stage;

import com.gabinx.chapters.logic.BlockLock;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.ItemVariant;
import com.gabinx.chapters.logic.LockRules;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StackEnchantments;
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

/**
 * Lock checks for a player. On the server they read {@link EffectiveStages} and the live {@link StageManager} book, on a
 * client what the server sent about its own player.
 * <p>
 * Every check here answers "not locked" for a machine: see {@link #isMachine}.
 */
public final class LockResolver {
    private LockResolver() {
    }

    /** Item restriction, counting a filled bucket as restricted while its fluid is. */
    public static boolean isRestricted(ServerPlayer player, ItemStack stack, Restriction restriction) {
        if (stack.isEmpty() || restriction == null) {
            return false;
        }
        Item item = stack.getItem();
        StageBook book = StageManager.get().book();
        if (!book.isListed(ContentKind.ITEM, BuiltInRegistries.ITEM.getKey(item))
                && !book.isListed(ContentKind.FLUID, bucketFluidId(item))
                && !book.carriesListed(stack)) {
            return false;
        }
        Set<ResourceLocation> owned = EffectiveStages.forLocks(player);
        return owned != null && isItemRestricted(stack, owned, restriction);
    }

    /** Same rule as {@link #isRestricted(ServerPlayer, ItemStack, Restriction)} with the player's stages already read. */
    public static boolean isItemRestricted(ItemStack stack, Set<ResourceLocation> owned, Restriction restriction) {
        Item item = stack.getItem();
        return StageManager.get().book().isStackRestricted(
                BuiltInRegistries.ITEM.getKey(item), bucketFluidId(item), stack, owned, restriction);
    }

    /** What loot gives this player in place of a stack that {@code restriction} refuses, {@code null} for nothing. */
    @Nullable
    public static ResourceLocation lootReplacement(ServerPlayer player, ItemStack stack, Restriction restriction) {
        Item item = stack.getItem();
        return StageManager.get().book().lootReplacement(
                BuiltInRegistries.ITEM.getKey(item), bucketFluidId(item), stack, EffectiveStages.view(player), restriction);
    }

    /** Without the stack, a lock on some stacks of the item does not count. */
    public static boolean isItemRestricted(Item item, Set<ResourceLocation> owned, Restriction restriction) {
        return StageManager.get().book().isItemOrFluidBucketRestricted(
                BuiltInRegistries.ITEM.getKey(item), bucketFluidId(item), owned, restriction);
    }

    /**
     * Whether {@code player} may not use, wear or hit with {@code stack} ({@code preventUse}). Only the item's own lock
     * counts, and those of its enchantments: what a filled bucket may do follows {@code preventTransfer} of its fluid. The client predicts from the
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
            if (!book.isListed(ContentKind.ITEM, itemId) && !book.carriesListed(stack) || isBuilder(player)) {
                return false;
            }
            Set<ResourceLocation> owned = EffectiveStages.forLocks(serverPlayer);
            return owned != null && book.isStackRestricted(itemId, null, stack, owned, Restriction.USE);
        }
        return player.level().isClientSide()
                && player.isLocalPlayer()
                && !isFree(player)
                && (isBlockedLocally(ContentKind.ITEM, itemId, Restriction.USE)
                        || ClientStageIndices.isVariantRestricted(itemId, stack, Restriction.USE)
                        || ClientStageIndices.carriesRestricted(stack, Restriction.USE));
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
        return isBuilder(player) || isMachine(player);
    }

    private static boolean isBuilder(Player player) {
        return player.isCreative() || player.isSpectator();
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
        return isBlocked(player, ContentKind.FLUID, StageDefinition.fluidKindRegistryKey(fluid), Restriction.TRANSFER);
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
        if (isBuilder(player)) {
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
        if (isBuilder(player)) {
            return false;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            return BlockLock.isRestricted(
                    StageManager.get().book(), block, () -> EffectiveStages.forLocks(serverPlayer), restriction);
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
        if (restriction == null || !book.isListed(kind, id)) {
            return false;
        }
        Set<ResourceLocation> owned = EffectiveStages.forLocks(player);
        return owned != null && book.isRestricted(kind, id, owned, restriction);
    }

    /**
     * The locks of one side, and what one player still has to gain there. Each question about stages has one body for the
     * server and for the client, and takes this.
     */
    private interface Side {
        /** This client, for its own player. */
        Side LOCAL = new Side() {
            @Override
            public Map<ResourceLocation, Set<ResourceLocation>> stages(ContentKind kind) {
                return ClientStageIndices.stages(kind);
            }

            @Override
            public List<ItemVariant> variants(ResourceLocation itemId) {
                return ClientStageIndices.variants(itemId);
            }

            @Override
            public Set<ResourceLocation> toGain(Set<ResourceLocation> defining) {
                return ClientStageCache.stagesToGain(defining);
            }
        };

        /** The stages of which one unlocks the content, for each locked id. */
        Map<ResourceLocation, Set<ResourceLocation>> stages(ContentKind kind);

        List<ItemVariant> variants(ResourceLocation itemId);

        /** Mostly {@code defining} itself: the indices hold immutable sets, safe to hand out. */
        Set<ResourceLocation> toGain(Set<ResourceLocation> defining);

        /** On a client this is its own player, whoever {@code player} is. */
        static Side of(Player player) {
            return player instanceof ServerPlayer serverPlayer ? new Server(serverPlayer) : LOCAL;
        }
    }

    /** Reads the player's stages only when something is locked, so never for content that no stage lists. */
    private record Server(ServerPlayer player) implements Side {
        @Override
        public Map<ResourceLocation, Set<ResourceLocation>> stages(ContentKind kind) {
            return StageManager.get().book().index().stages(kind);
        }

        @Override
        public List<ItemVariant> variants(ResourceLocation itemId) {
            return StageManager.get().book().variants(itemId);
        }

        @Override
        public Set<ResourceLocation> toGain(Set<ResourceLocation> defining) {
            Set<ResourceLocation> owned = EffectiveStages.forLocks(player);
            return owned == null ? Set.of() : LockRules.stagesToGain(defining, owned);
        }
    }

    /** Stages of which any one unlocks the item, or empty when it is not locked for the player. */
    public static Set<ResourceLocation> stagesUnlockingItem(Player player, Item item) {
        return ofItem(Side.of(player), item);
    }

    /** Same for a stack: when its item is free, the first lock on such stacks counts, then that of an enchantment. */
    public static Set<ResourceLocation> stagesUnlockingItem(Player player, ItemStack stack) {
        return ofStack(Side.of(player), stack);
    }

    /** Same as {@link #stagesUnlockingItem} for a fluid. */
    public static Set<ResourceLocation> stagesUnlockingFluid(Player player, Fluid fluid) {
        return of(Side.of(player), ContentKind.FLUID, StageDefinition.fluidKindRegistryKey(fluid));
    }

    /** Same as {@link #stagesUnlockingItem} for a recipe id, whatever its output is. */
    public static Set<ResourceLocation> stagesUnlockingRecipe(Player player, ResourceLocation recipeId) {
        return of(Side.of(player), ContentKind.RECIPE, recipeId);
    }

    /** Same as {@link #stagesUnlockingItem} for a dimension. The dimension index is not mirrored on the client. */
    public static Set<ResourceLocation> stagesUnlockingDimension(ServerPlayer player, ResourceLocation dimensionId) {
        return of(Side.of(player), ContentKind.DIMENSION, dimensionId);
    }

    /** Same as {@link #stagesUnlockingItem} for a block in the world, on both sides. */
    public static Set<ResourceLocation> stagesUnlockingBlock(Player player, Block block) {
        return ofBlock(Side.of(player), block);
    }

    /** Same as {@link #stagesUnlockingItem} for content of any kind. A client knows the kinds that are sent there. */
    public static Set<ResourceLocation> stagesUnlocking(Player player, ContentKind kind, ResourceLocation id) {
        return of(Side.of(player), kind, id);
    }

    /** Same as {@link #stagesUnlockingItem} for the local player of this client, from the mirrored indices. */
    public static Set<ResourceLocation> localStagesUnlockingItem(Item item) {
        return ofItem(Side.LOCAL, item);
    }

    public static Set<ResourceLocation> localStagesUnlockingItem(ItemStack stack) {
        return ofStack(Side.LOCAL, stack);
    }

    /** Same as {@link #localStagesUnlockingItem} for a fluid. */
    public static Set<ResourceLocation> localStagesUnlockingFluid(Fluid fluid) {
        return of(Side.LOCAL, ContentKind.FLUID, StageDefinition.fluidKindRegistryKey(fluid));
    }

    /** Same as {@link #localStagesUnlockingItem} for a block in the world. */
    public static Set<ResourceLocation> localStagesUnlockingBlock(Block block) {
        return ofBlock(Side.LOCAL, block);
    }

    private static Set<ResourceLocation> ofItem(Side side, Item item) {
        Set<ResourceLocation> forItem = of(side, ContentKind.ITEM, BuiltInRegistries.ITEM.getKey(item));
        return forItem.isEmpty() ? of(side, ContentKind.FLUID, bucketFluidId(item)) : forItem;
    }

    private static Set<ResourceLocation> ofStack(Side side, ItemStack stack) {
        Set<ResourceLocation> forItem = ofItem(side, stack.getItem());
        if (!forItem.isEmpty()) {
            return forItem;
        }
        for (ItemVariant variant : side.variants(BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
            Set<ResourceLocation> stages = side.toGain(variant.lock().stages());
            if (!stages.isEmpty() && variant.matches().test(stack)) {
                return stages;
            }
        }
        if (!side.stages(ContentKind.ENCHANTMENT).isEmpty()) {
            ResourceLocation locked = StackEnchantments.first(
                    stack, enchantment -> !of(side, ContentKind.ENCHANTMENT, enchantment).isEmpty());
            return of(side, ContentKind.ENCHANTMENT, locked);
        }
        return Set.of();
    }

    private static Set<ResourceLocation> ofBlock(Side side, Block block) {
        Set<ResourceLocation> own = of(side, ContentKind.BLOCK, BuiltInRegistries.BLOCK.getKey(block));
        Block itemForm = BlockLock.itemForm(block);
        return own.isEmpty() && itemForm != block
                ? of(side, ContentKind.BLOCK, BuiltInRegistries.BLOCK.getKey(itemForm))
                : own;
    }

    private static Set<ResourceLocation> of(Side side, ContentKind kind, @Nullable ResourceLocation id) {
        Set<ResourceLocation> defining = id == null ? null : side.stages(kind).get(id);
        return defining == null ? Set.of() : side.toGain(defining);
    }
}
