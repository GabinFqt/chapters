package com.gabinx.chapters.mixin.compat.immersiveengineering;

import blusunrize.immersiveengineering.api.crafting.cache.CachedRecipeList;
import com.gabinx.chapters.compat.immersiveengineering.ImmersiveMachines;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** The way out of the lists that all machines share: the lists themselves stay whole. */
@Mixin(value = CachedRecipeList.class, remap = false)
public abstract class CachedRecipeListMixin {
    @Guards("locked recipes in the ovens, the sawmill and the cloche of Immersive Engineering")
    @ModifyReturnValue(method = "getRecipes", at = @At("RETURN"))
    private <R extends Recipe<?>> List<RecipeHolder<R>> chapters$hideLockedRecipes(
            List<RecipeHolder<R>> all, @Local(argsOnly = true) Level level) {
        return ImmersiveMachines.filter(all, level);
    }
}
