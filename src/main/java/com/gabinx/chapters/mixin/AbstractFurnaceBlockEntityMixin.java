package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.MachineResults;
import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.stage.StationGate;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/**
 * Furnace, blast furnace, smoker, and modded furnaces that keep the vanilla tick. A locked recipe is the same as no
 * recipe: no fuel is burnt and nothing is consumed.
 */
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class AbstractFurnaceBlockEntityMixin implements MachineResults.UsedRecipes {
    @Shadow
    @Final
    private Reference2IntOpenHashMap<ResourceKey<Recipe<?>>> recipesUsed;

    @Override
    public Iterable<ResourceKey<Recipe<?>>> chapters$usedRecipes() {
        return recipesUsed.keySet();
    }

    @Guards("locked recipes in furnaces, blast furnaces and smokers")
    @ModifyExpressionValue(
            method = "serverTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/crafting/RecipeManager$CachedCheck;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/server/level/ServerLevel;)Ljava/util/Optional;"
            )
    )
    private static <T extends AbstractCookingRecipe> Optional<RecipeHolder<T>> chapters$hideLockedRecipe(
            Optional<RecipeHolder<T>> found, @Local(argsOnly = true) AbstractFurnaceBlockEntity furnace) {
        return StationGate.filterFurnace(found, furnace);
    }

    /**
     * Asked when the input changes, and kept until it changes again. So while everything that fits is locked, the time of
     * the first recipe stays: the stage may come with the input still there.
     */
    @Guards("cooking time of a recipe that a furnace makes in place of a locked one")
    @ModifyExpressionValue(
            method = "getTotalCookTime",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/crafting/RecipeManager$CachedCheck;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/server/level/ServerLevel;)Ljava/util/Optional;"
            )
    )
    private static <T extends AbstractCookingRecipe> Optional<RecipeHolder<T>> chapters$timeOfTheNextRecipe(
            Optional<RecipeHolder<T>> found, @Local(argsOnly = true) AbstractFurnaceBlockEntity furnace) {
        return StationGate.filterFurnace(found, furnace).or(() -> found);
    }
}
