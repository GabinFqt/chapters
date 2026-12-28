package com.gabinx.chapters.mixin;

import com.gabinx.chapters.stage.GenericGate;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.crafting.RecipeCache;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/**
 * The game's cache of crafting recipes, by ingredients. Mods share one between their machines, so it keeps what everybody
 * would find, and each machine gets its own answer on the way out.
 */
@Mixin(RecipeCache.class)
public abstract class RecipeCacheMixin {
    @Unique
    @Nullable
    private BlockEntity chapters$machine;

    @ModifyExpressionValue(
            method = "compute",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getRecipeManager()Lnet/minecraft/world/item/crafting/RecipeManager;")
    )
    private RecipeManager chapters$askForEverybody(RecipeManager manager) {
        this.chapters$machine = GenericGate.suspend();
        return manager;
    }

    @ModifyReturnValue(method = "compute", at = @At("RETURN"))
    private <T extends RecipeHolder<?>> Optional<T> chapters$askForMachineAgain(Optional<T> found) {
        GenericGate.resume(this.chapters$machine);
        this.chapters$machine = null;
        return found;
    }

    @ModifyReturnValue(method = "get", at = @At("RETURN"))
    private <T extends RecipeHolder<?>> Optional<T> chapters$hideLockedRecipe(
            Optional<T> found, @Local(argsOnly = true) Level level) {
        return GenericGate.filter(found, level);
    }
}
