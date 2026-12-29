package com.gabinx.chapters.mixin;

import com.gabinx.chapters.stage.GenericGate;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/**
 * How a machine asks which recipe fits what it holds. Not {@code byKey} or {@code getRecipes}: those say nothing of a
 * level or an input, and mods fill lists for the whole game from them. {@link RecipeMapMixin} has the other way.
 */
@Mixin(RecipeManager.class)
public abstract class RecipeManagerMixin {
    /**
     * The game takes the first recipe that {@code RecipeMap} finds, which is filtered too. Without this pause a machine
     * would go on to the next recipe for the same items instead of doing nothing, which no other lock does.
     */
    @WrapMethod(method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;")
    private <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeHolder<T>> chapters$hideLockedRecipe(
            RecipeType<T> type, I input, Level level, Operation<Optional<RecipeHolder<T>>> original) {
        BlockEntity machine = GenericGate.suspend();
        if (machine == null) {
            return original.call(type, input, level);
        }
        Optional<RecipeHolder<T>> found;
        try {
            found = original.call(type, input, level);
        } finally {
            GenericGate.resume(machine);
        }
        return GenericGate.filter(found, input, level);
    }

    /** The recipe that the machine had last time, when it still fits: the search above is then left out. */
    @ModifyExpressionValue(
            method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/crafting/RecipeHolder;)Ljava/util/Optional;",
            at = @At(value = "INVOKE", target = "Ljava/util/Optional;of(Ljava/lang/Object;)Ljava/util/Optional;")
    )
    private <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeHolder<T>> chapters$hideLockedLastRecipe(
            Optional<RecipeHolder<T>> found, @Local(argsOnly = true) I input, @Local(argsOnly = true) Level level) {
        return GenericGate.filter(found, input, level);
    }
}
