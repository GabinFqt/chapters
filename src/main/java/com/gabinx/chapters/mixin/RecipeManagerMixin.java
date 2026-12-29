package com.gabinx.chapters.mixin;

import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.stage.GenericGate;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.Optional;

/**
 * The ways a machine asks which recipe fits what it holds. Not {@code byKey}, {@code byType} or
 * {@code getAllRecipesFor}: those say nothing of a level or an input, and mods fill lists for the whole game from them.
 */
@Mixin(RecipeManager.class)
public abstract class RecipeManagerMixin {
    /** The one that every other form ends in. */
    @Guards(Guards.OTHER_MACHINES)
    @ModifyReturnValue(
            method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/crafting/RecipeHolder;)Ljava/util/Optional;",
            at = @At("RETURN")
    )
    private <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeHolder<T>> chapters$hideLockedRecipe(
            Optional<RecipeHolder<T>> found, @Local(argsOnly = true) I input, @Local(argsOnly = true) Level level) {
        return GenericGate.filter(found, input, level);
    }

    @Guards(Guards.OTHER_MACHINES)
    @ModifyReturnValue(method = "getRecipesFor", at = @At("RETURN"))
    private <T extends RecipeHolder<?>> List<T> chapters$hideLockedRecipes(
            List<T> found, @Local(argsOnly = true) Level level) {
        return GenericGate.filter(found, level);
    }

    @Guards("keeping machines of other mods fast while their recipe is locked")
    @ModifyReturnValue(method = "createCheck", at = @At("RETURN"))
    private static <I extends RecipeInput, T extends Recipe<I>> RecipeManager.CachedCheck<I, T> chapters$filterCheck(
            RecipeManager.CachedCheck<I, T> check) {
        return GenericGate.filtered(check);
    }
}
