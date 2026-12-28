package com.gabinx.chapters.event;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.ChaptersRegistries;
import com.gabinx.chapters.logic.CraftGate;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Craft locks of the campfire and the brewing stand. Same rule as {@link com.gabinx.chapters.stage.StationGate}: the
 * player who puts the food on a campfire, the player who placed a brewing stand.
 */
public final class SlowStations {
    private static final int BOTTLES = 3;
    private static final int INGREDIENT_SLOT = 3;
    /** For a craft that has no recipe id. No stage can list it. */
    @Nullable
    private static final ResourceLocation NO_RECIPE = null;

    private SlowStations() {
    }

    public static boolean refusesFood(ServerPlayer cook, CampfireBlockEntity campfire, ItemStack food) {
        if (StageManager.get().book().hasNoCraftLocks() || Exemptions.isFree(cook)) {
            return false;
        }
        var recipe = campfire.getCookableRecipe(food).orElse(null);
        if (recipe == null) {
            return false;
        }
        ItemStack result = recipe.value().getResultItem(cook.registryAccess());
        if (!isLocked(recipe.id(), result, () -> EffectiveStages.view(cook))) {
            return false;
        }
        CraftingHandler.tellBlocked(cook, result.getHoverName(), true);
        return true;
    }

    /**
     * On every tick of a stand that has something to brew, so with three mixes at most and only for a stand whose owner
     * is known. A brew has no recipe id: only its output can be locked.
     */
    public static boolean refusesBrew(BrewingStandBlockEntity stand) {
        if (StageManager.get().book().hasNoCraftLocks()
                || !ChaptersConfig.lockMachinesByOwner()
                || !(stand.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        UUID owner = stand.getExistingDataOrNull(ChaptersRegistries.MACHINE_OWNER);
        if (owner == null) {
            return false;
        }
        ItemStack ingredient = stand.getItem(INGREDIENT_SLOT);
        for (int slot = 0; slot < BOTTLES; slot++) {
            ItemStack bottle = stand.getItem(slot);
            if (bottle.isEmpty() || !level.potionBrewing().hasMix(bottle, ingredient)) {
                continue;
            }
            ItemStack brewed = level.potionBrewing().mix(ingredient, bottle);
            if (isLocked(NO_RECIPE, brewed, () -> EffectiveStages.view(level.getServer(), owner))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isLocked(
            @Nullable ResourceLocation recipe, ItemStack result, Supplier<Set<ResourceLocation>> stages) {
        return CraftGate.blocksStation(
                StageManager.get().book(),
                recipe,
                result.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(result.getItem()),
                result.isEmpty() ? null : LockResolver.bucketFluidId(result.getItem()),
                stages);
    }
}
