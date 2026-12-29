package com.gabinx.chapters.mixin;

import com.gabinx.chapters.stage.GenericGate;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/**
 * What {@code RecipeManager.createCheck} gives: it remembers the last recipe, to try it first. It has to remember a
 * locked one too, or a refused machine would search the whole list again on every tick. So the answer is filtered here,
 * after that, and not in the manager.
 */
@Mixin(targets = "net.minecraft.world.item.crafting.RecipeManager$1")
public abstract class CachedCheckMixin {
    @Unique
    @Nullable
    private BlockEntity chapters$machine;

    @ModifyExpressionValue(
            method = "getRecipeFor",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;recipeAccess()Lnet/minecraft/world/item/crafting/RecipeManager;")
    )
    private RecipeManager chapters$askForEverybody(RecipeManager manager) {
        this.chapters$machine = GenericGate.suspend();
        return manager;
    }

    @ModifyReturnValue(method = "getRecipeFor", at = @At("RETURN"))
    private <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeHolder<T>> chapters$hideLockedRecipe(
            Optional<RecipeHolder<T>> found, @Local(argsOnly = true) I input, @Local(argsOnly = true) ServerLevel level) {
        GenericGate.resume(this.chapters$machine);
        this.chapters$machine = null;
        return GenericGate.filter(found, input, level);
    }
}
