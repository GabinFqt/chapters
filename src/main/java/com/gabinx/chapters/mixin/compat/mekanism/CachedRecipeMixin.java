package com.gabinx.chapters.mixin.compat.mekanism;

import com.gabinx.chapters.compat.mekanism.RecipePermit;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import mekanism.api.recipes.cache.CachedRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A locked recipe waits as if redstone had stopped the machine: nothing is used up, and it goes on with the stage.
 * Hiding the recipe from the machine would not do that, because Mekanism only searches again when a slot changes.
 */
@Mixin(value = CachedRecipe.class, remap = false)
public abstract class CachedRecipeMixin implements RecipePermit.Holder {
    @Unique
    private RecipePermit chapters$permit;

    @Override
    public void chapters$setPermit(RecipePermit permit) {
        chapters$permit = permit;
    }

    /** The first question of the method is whether the machine may run at all. The second one is about errors. */
    @Guards("stopping the machines of Mekanism on a locked recipe")
    @ModifyExpressionValue(
            method = "process",
            at = @At(value = "INVOKE", target = "Ljava/util/function/BooleanSupplier;getAsBoolean()Z", ordinal = 0)
    )
    private boolean chapters$waitForPermit(boolean canRun) {
        return canRun && (chapters$permit == null || !chapters$permit.isRefused());
    }
}
