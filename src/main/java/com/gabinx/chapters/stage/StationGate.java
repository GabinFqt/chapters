package com.gabinx.chapters.stage;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.CraftGate;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

//? if <26 {
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
//?}

/**
 * Craft locks outside the crafting grid. A menu knows its player; a furnace or a Crafter only knows who placed it.
 * <p>
 * The checks sit where each vanilla station uses its recipe. The machines of mods that nobody has looked at are asked
 * for in {@link GenericGate}, on the way out of {@code RecipeManager}.
 */
public final class StationGate {
    private StationGate() {
    }

    /** Empties the result slot of a station menu when its player may not craft what it shows. */
    public static void clearLockedResult(ServerPlayer player, AbstractContainerMenu menu, int resultSlot) {
        Slot slot = menu.getSlot(resultSlot);
        if (!isLockedResult(player, slot)) {
            return;
        }
        slot.set(ItemStack.EMPTY);
        // The client predicted the result with its own recipes, and the server never announced one to take back.
        //? if <26 {
        player.connection.send(new ClientboundContainerSetSlotPacket(
                menu.containerId, menu.incrementStateId(), resultSlot, ItemStack.EMPTY));
        //?}
    }

    /** Whether the slot shows the result of a recipe that the player may not craft in a station. */
    public static boolean isLockedResult(ServerPlayer player, Slot slot) {
        ItemStack result = slot.getItem();
        // A menu stores the recipe of a non-empty result via setRecipeUsed. An anvil or a grindstone has none.
        return !result.isEmpty()
                && slot.container instanceof ResultContainer container
                && container.getRecipeUsed() != null
                && !StageManager.get().book().hasNoCraftLocks()
                && !LockResolver.isFree(player)
                && blocks(container.getRecipeUsed().id(), result, () -> EffectiveStages.view(player));
    }

    /**
     * The recipe a furnace found, or when that is locked for the owner the next one that fits, if any. Runs on every tick
     * of a lit furnace.
     */
    public static <T extends AbstractCookingRecipe> Optional<RecipeHolder<T>> filterFurnace(
            Optional<RecipeHolder<T>> found, AbstractFurnaceBlockEntity furnace) {
        if (found.isEmpty()
                || StageManager.get().book().hasNoCraftLocks()
                || !(furnace.getLevel() instanceof ServerLevel level)) {
            return found;
        }
        //? if <26 {
        Predicate<RecipeHolder<T>> allowed = recipe -> !isLockedForOwner(
                level, furnace, recipe.id(), recipe.value().getResultItem(level.registryAccess()));
        //?} else {
        /*Predicate<RecipeHolder<T>> allowed = recipe -> !isLockedForOwner(
                level, furnace, recipe.id(), recipe.value().assemble(new SingleRecipeInput(furnace.getItem(0))));
        *///?}
        return allowed.test(found.get()) ? found
                : NextRecipe.after(found.get(), new SingleRecipeInput(furnace.getItem(0)), level, furnace, allowed);
    }

    /** Same for the recipe a Crafter found. Runs on a redstone pulse or a slot change. */
    public static Optional<RecipeHolder<CraftingRecipe>> filterCrafter(
            Optional<RecipeHolder<CraftingRecipe>> found, BlockEntity crafter, CraftingInput input) {
        if (found.isEmpty()
                || StageManager.get().book().hasNoCraftLocks()
                || !(crafter.getLevel() instanceof ServerLevel level)) {
            return found;
        }
        // Assembled, because special recipes have no fixed result.
        //? if <26 {
        Predicate<RecipeHolder<CraftingRecipe>> allowed = recipe -> !isLockedForOwner(
                level, crafter, recipe.id(), recipe.value().assemble(input, level.registryAccess()));
        //?} else {
        /*Predicate<RecipeHolder<CraftingRecipe>> allowed = recipe -> !isLockedForOwner(
                level, crafter, recipe.id(), recipe.value().assemble(input));
        *///?}
        return allowed.test(found.get()) ? found : NextRecipe.after(found.get(), input, level, crafter, allowed);
    }

    /** Whether the machine may craft this for its owner. The question that machines of other mods ask. */
    public static boolean mayCraft(BlockEntity machine, @Nullable ResourceLocation recipeId, ItemStack result) {
        return StageManager.get().book().hasNoCraftLocks()
                || !(machine.getLevel() instanceof ServerLevel level)
                || !isLockedForOwner(level, machine, recipeId, result);
    }

    /** Same for a machine whose placer is found in another way than {@link MachineOwners#ownerOf}. */
    public static boolean mayCraft(
            MinecraftServer server, BlockEntity machine, @Nullable UUID placer, @Nullable ResourceLocation recipeId, ItemStack result) {
        return !MachineOwners.refuses(machine, placer, player -> !mayCraft(server, player, recipeId, result));
    }

    /** @param owner {@code null} when nobody knows: the craft is then allowed */
    public static boolean mayCraft(
            MinecraftServer server, @Nullable UUID owner, @Nullable ResourceLocation recipeId, ItemStack result) {
        return owner == null
                || !ChaptersConfig.lockMachinesByOwner()
                || !blocks(recipeId, result, () -> EffectiveStages.view(server, owner));
    }

    public static boolean mayCraft(ServerPlayer player, @Nullable ResourceLocation recipeId, ItemStack result) {
        return LockResolver.isFree(player) || !blocks(recipeId, result, () -> EffectiveStages.view(player));
    }

    /** Same as {@link #mayCraft} for an output that is not an item. */
    public static boolean mayProduce(BlockEntity machine, ContentKind kind, ResourceLocation id) {
        StageBook book = StageManager.get().book();
        if (!book.isRestricted(kind, id, Set.of(), Restriction.STATION)
                || !ChaptersConfig.lockMachinesByOwner()
                || !(machine.getLevel() instanceof ServerLevel level)) {
            return true;
        }
        MinecraftServer server = level.getServer();
        return !MachineOwners.refuses(
                machine, MachineOwners.resolve(machine), player -> !mayProduce(server, player, kind, id));
    }

    /** @param owner {@code null} when nobody knows: the output is then allowed */
    public static boolean mayProduce(
            MinecraftServer server, @Nullable UUID owner, ContentKind kind, ResourceLocation id) {
        StageBook book = StageManager.get().book();
        if (owner == null
                || !book.isRestricted(kind, id, Set.of(), Restriction.STATION)
                || !ChaptersConfig.lockMachinesByOwner()) {
            return true;
        }
        Set<ResourceLocation> owned = EffectiveStages.view(server, owner);
        return owned == null || !book.isRestricted(kind, id, owned, Restriction.STATION);
    }

    private static boolean isLockedForOwner(
            ServerLevel level, BlockEntity machine, @Nullable ResourceLocation recipeId, ItemStack result) {
        // The first question is for somebody without any stage: only a craft that is locked at all looks for an owner.
        return ChaptersConfig.lockMachinesByOwner()
                && blocks(recipeId, result, Set::of)
                && !mayCraft(level.getServer(), machine, MachineOwners.resolve(machine), recipeId, result);
    }

    /** Whether a player without any stage could not craft this. For a mod that wants to know it before it looks for an owner. */
    public static boolean isLockedForSomebody(@Nullable ResourceLocation recipeId, ItemStack result) {
        return blocks(recipeId, result, Set::of);
    }

    private static boolean blocks(
            @Nullable ResourceLocation recipeId, ItemStack result, Supplier<Set<ResourceLocation>> crafterStages) {
        boolean noResult = result.isEmpty();
        return CraftGate.blocksStation(
                StageManager.get().book(),
                recipeId,
                noResult ? null : BuiltInRegistries.ITEM.getKey(result.getItem()),
                noResult ? null : LockResolver.bucketFluidId(result.getItem()),
                noResult ? null : result,
                crafterStages);
    }
}
