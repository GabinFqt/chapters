package com.gabinx.chapters.mixin.compat.create;

import com.gabinx.chapters.compat.create.CreateGate;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/** The search of the Mechanical Crafters. Without a recipe they throw the ingredients out, and nothing is used up. */
@Mixin(value = RecipeGridHandler.class, remap = false)
public abstract class RecipeGridHandlerMixin {
    @Guards("locked crafting recipes in the Mechanical Crafters")
    @ModifyExpressionValue(
            method = "tryToApplyRecipe",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/crafting/RecipeManager;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;")
    )
    private static Optional<RecipeHolder<CraftingRecipe>> chapters$hideLockedCrafting(
            Optional<RecipeHolder<CraftingRecipe>> found, @Local CraftingInput input) {
        return CreateGate.filterCrafting(found, input);
    }

    @Guards("locked mechanical crafting recipes")
    @ModifyExpressionValue(
            method = "tryToApplyRecipe",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/AllRecipeTypes;find(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;")
    )
    private static Optional<RecipeHolder<Recipe<CraftingInput>>> chapters$hideLockedMechanical(
            Optional<RecipeHolder<Recipe<CraftingInput>>> found, @Local CraftingInput input) {
        return CreateGate.filterCrafting(found, input);
    }
}
