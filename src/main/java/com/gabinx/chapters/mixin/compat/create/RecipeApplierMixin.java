package com.gabinx.chapters.mixin.compat.create;

import com.gabinx.chapters.compat.create.CreateGate;
import com.gabinx.chapters.hook.Guards;
import com.simibubi.create.foundation.recipe.RecipeApplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Where an Encased Fan turns an item into its results, once at the end of its processing time. {@code null} is what it reads
 * as no recipe: the item stays as it is.
 */
@Mixin(value = RecipeApplier.class, remap = false)
public abstract class RecipeApplierMixin {
    @Guards("locked recipes of the Encased Fan")
    @Inject(
            method = "applyRecipeOn(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/crafting/Recipe;Z)Ljava/util/List;",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void chapters$refuseLockedRecipe(
            Level level, ItemStack stack, Recipe<?> recipe, boolean returnRemainder, CallbackInfoReturnable<List<ItemStack>> cir) {
        if (!CreateGate.mayFanUse(recipe)) {
            cir.setReturnValue(null);
        }
    }
}
