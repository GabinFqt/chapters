package com.gabinx.chapters.mixin;

import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.stage.GenericGate;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeCache;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

//? if <26 {
import net.minecraft.world.level.Level;
//?} else {
/*import net.minecraft.server.level.ServerLevel;
*///?}

/**
 * The game's cache of crafting recipes, by ingredients. Mods share one between their machines, so it keeps what everybody
 * would find, and each machine gets its own answer on the way out.
 */
@Mixin(RecipeCache.class)
public abstract class RecipeCacheMixin {
    @Guards("keeping a refused craft of one machine out of the cache that all share")
    @WrapMethod(method = "compute")
    //? if <26 {
    private Optional<RecipeHolder<CraftingRecipe>> chapters$askForEverybody(
            CraftingInput input, Level level, Operation<Optional<RecipeHolder<CraftingRecipe>>> original) {
    //?} else {
    /*private Optional<RecipeHolder<CraftingRecipe>> chapters$askForEverybody(
            CraftingInput input, ServerLevel level, Operation<Optional<RecipeHolder<CraftingRecipe>>> original) {
    *///?}
        return GenericGate.askForEverybody(() -> original.call(input, level));
    }

    @Guards(Guards.OTHER_MACHINES)
    @ModifyReturnValue(method = "get", at = @At("RETURN"))
    //? if <26 {
    private Optional<RecipeHolder<CraftingRecipe>> chapters$hideLockedRecipe(
            Optional<RecipeHolder<CraftingRecipe>> found,
            @Local(argsOnly = true) CraftingInput input,
            @Local(argsOnly = true) Level level) {
    //?} else {
    /*private Optional<RecipeHolder<CraftingRecipe>> chapters$hideLockedRecipe(
            Optional<RecipeHolder<CraftingRecipe>> found,
            @Local(argsOnly = true) CraftingInput input,
            @Local(argsOnly = true) ServerLevel level) {
    *///?}
        return GenericGate.filter(found, input, level);
    }
}
