package com.gabinx.chapters.event;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

//? if <26 {
import net.minecraft.resources.ResourceLocation;
//?} else {
/*import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
*///?}

/**
 * The result slot of a machine that worked for somebody else. The machine is right to work, and the player who clicks
 * still takes out only what they may make: see {@link com.gabinx.chapters.stage.MachineOwners}. Runs for one click on
 * such a slot, never on a tick.
 */
public final class MachineResults {
    private static final int FURNACE_RESULT = 2;

    /** Result slots of the machines of other mods. */
    private static final List<Predicate<Slot>> SLOTS = new CopyOnWriteArrayList<>();

    /** What the mixin on the furnace adds to it. */
    public interface UsedRecipes {
        /** The recipes it has made something with since a player last emptied it. */
        //? if <26 {
        Iterable<ResourceLocation> chapters$usedRecipes();
        //?} else {
        /*Iterable<ResourceKey<Recipe<?>>> chapters$usedRecipes();
        *///?}
    }

    private MachineResults() {
    }

    /** Called while mods are constructed. */
    public static void track(Predicate<Slot> results) {
        SLOTS.add(results);
    }

    static boolean isResult(Slot slot) {
        if (slot.container instanceof AbstractFurnaceBlockEntity) {
            return slot.getContainerSlot() == FURNACE_RESULT;
        }
        for (Predicate<Slot> results : SLOTS) {
            if (results.test(slot)) {
                return true;
            }
        }
        return false;
    }

    /** Whether the player may not make what lies in this slot, for which {@link #isResult} is true. */
    static boolean isLocked(ServerPlayer player, Slot slot) {
        ItemStack result = slot.getItem();
        return !result.isEmpty()
                && ChaptersConfig.lockMachinesByOwner()
                && (LockResolver.isRestricted(player, result, Restriction.STATION) || lockedRecipe(player, slot) != null);
    }

    /**
     * The recipe that locks the slot: every one that can have made this stack is locked for the player. Only a furnace
     * says which ones it used, so for other machines the lock of the item is all that counts.
     */
    @Nullable
    static RecipeHolder<?> lockedRecipe(ServerPlayer player, Slot slot) {
        if (!(slot.container instanceof UsedRecipes furnace) || StageManager.get().book().index().stages(ContentKind.RECIPE).isEmpty()) {
            return null;
        }
        RecipeHolder<?> locked = null;
        //? if <26 {
        for (ResourceLocation id : furnace.chapters$usedRecipes()) {
            RecipeHolder<?> recipe = player.level().getServer().getRecipeManager().byKey(id).orElse(null);
            if (recipe == null || !recipe.value().getResultItem(player.registryAccess()).is(slot.getItem().getItem())) {
        //?} else {
        /*for (ResourceKey<Recipe<?>> id : furnace.chapters$usedRecipes()) {
            RecipeHolder<?> recipe = player.level().getServer().getRecipeManager().byKey(id).orElse(null);
            if (recipe == null
                    || !(recipe.value() instanceof AbstractCookingRecipe cooking)
                    || !cooking.assemble(new SingleRecipeInput(ItemStack.EMPTY)).is(slot.getItem().getItem())) {
        *///?}
                continue;
            }
            //? if <26 {
            if (!LockResolver.isRecipeRestricted(player, id, Restriction.STATION)) {
            //?} else {
            /*if (!LockResolver.isRecipeRestricted(player, id.identifier(), Restriction.STATION)) {
            *///?}
                return null;
            }
            locked = recipe;
        }
        return locked;
    }
}
