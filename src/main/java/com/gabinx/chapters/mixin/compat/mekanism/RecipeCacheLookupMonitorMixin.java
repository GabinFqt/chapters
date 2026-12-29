package com.gabinx.chapters.mixin.compat.mekanism;

import com.gabinx.chapters.compat.mekanism.RecipePermit;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mekanism.api.recipes.MekanismRecipe;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.common.recipe.lookup.IRecipeLookupHandler;
import mekanism.common.recipe.lookup.monitor.RecipeCacheLookupMonitor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Where every machine of Mekanism takes up a recipe: the single ones, the factories, the evaporation tower and the
 * Robit. The recipe goes on with the machine it is for, because it does not know that itself.
 */
@Mixin(value = RecipeCacheLookupMonitor.class, remap = false)
public abstract class RecipeCacheLookupMonitorMixin {
    @Guards("locked recipes in the machines of Mekanism")
    @WrapOperation(
            method = "createNewCachedRecipe",
            at = @At(
                    value = "INVOKE",
                    target = "Lmekanism/common/recipe/lookup/IRecipeLookupHandler;createNewCachedRecipe(Lmekanism/api/recipes/MekanismRecipe;I)Lmekanism/api/recipes/cache/CachedRecipe;")
    )
    private CachedRecipe<?> chapters$attachPermit(
            IRecipeLookupHandler<?> machine, MekanismRecipe<?> recipe, int index, Operation<CachedRecipe<?>> original) {
        CachedRecipe<?> cached = original.call(machine, recipe, index);
        if (cached instanceof RecipePermit.Holder holder) {
            holder.chapters$setPermit(new RecipePermit(machine, recipe));
        }
        return cached;
    }
}
