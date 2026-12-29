package com.gabinx.chapters.mixin;

import com.gabinx.chapters.stage.GenericGate;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeCache;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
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
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;recipeAccess()Lnet/minecraft/world/item/crafting/RecipeManager;")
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
    private Optional<RecipeHolder<CraftingRecipe>> chapters$hideLockedRecipe(
            Optional<RecipeHolder<CraftingRecipe>> found,
            @Local(argsOnly = true) CraftingInput input,
            @Local(argsOnly = true) ServerLevel level) {
        return GenericGate.filter(found, input, level);
    }
}
