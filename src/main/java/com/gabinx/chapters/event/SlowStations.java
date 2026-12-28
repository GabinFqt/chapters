package com.gabinx.chapters.event;

import com.gabinx.chapters.api.MachineGate;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;

import java.util.UUID;

/**
 * Craft locks of the campfire and the brewing stand. Same rule as for the other stations, asked through {@link MachineGate}: the
 * player who puts the food on a campfire, the player who placed a brewing stand.
 */
public final class SlowStations {
    private static final int BOTTLES = 3;
    private static final int INGREDIENT_SLOT = 3;

    private SlowStations() {
    }

    public static boolean refusesFood(ServerPlayer cook, ServerLevel level, ItemStack food) {
        if (StageManager.get().book().hasNoCraftLocks()) {
            return false;
        }
        RecipeHolder<CampfireCookingRecipe> recipe = level.recipeAccess()
                .getRecipeFor(RecipeType.CAMPFIRE_COOKING, new SingleRecipeInput(food), level)
                .orElse(null);
        if (recipe == null) {
            return false;
        }
        ItemStack result = recipe.value().assemble(new SingleRecipeInput(food));
        if (MachineGate.mayCraft(cook, recipe.id().identifier(), result)) {
            return false;
        }
        if (LockResolver.isRestricted(cook, result, Restriction.STATION)) {
            LockMessages.craft(cook, result);
        } else {
            LockMessages.recipe(cook, result, recipe.id().identifier());
        }
        return true;
    }

    /**
     * On every tick of a stand that has something to brew, so with three mixes at most and only for a stand whose owner
     * is known. A brew has no recipe id: only its output can be locked, down to one kind of potion.
     */
    public static boolean refusesBrew(BrewingStandBlockEntity stand) {
        if (StageManager.get().book().hasNoCraftLocks() || !(stand.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        UUID owner = MachineGate.getOwner(stand);
        if (owner == null) {
            return false;
        }
        ItemStack ingredient = stand.getItem(INGREDIENT_SLOT);
        for (int slot = 0; slot < BOTTLES; slot++) {
            ItemStack bottle = stand.getItem(slot);
            if (!bottle.isEmpty()
                    && level.potionBrewing().hasMix(bottle, ingredient)
                    && !MachineGate.mayCraft(
                            level.getServer(), owner, null, level.potionBrewing().mix(ingredient, bottle))) {
                return true;
            }
        }
        return false;
    }
}
