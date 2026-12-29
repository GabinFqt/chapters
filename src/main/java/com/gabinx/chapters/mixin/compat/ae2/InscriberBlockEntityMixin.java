package com.gabinx.chapters.mixin.compat.ae2;

import appeng.blockentity.misc.InscriberBlockEntity;
import appeng.recipes.handlers.InscriberRecipe;
import com.gabinx.chapters.compat.ae2.Ae2Machines;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The Inscriber goes through a list of its own, which {@code RecipeManager} never sees. */
@Mixin(value = InscriberBlockEntity.class, remap = false)
public abstract class InscriberBlockEntityMixin {
    @Nullable
    @Guards("locked recipes in the AE2 Inscriber")
    @ModifyExpressionValue(
            method = "getTask",
            at = @At(
                    value = "INVOKE",
                    target = "Lappeng/blockentity/misc/InscriberRecipes;findRecipe(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;Z)Lappeng/recipes/handlers/InscriberRecipe;")
    )
    private InscriberRecipe chapters$hideLockedRecipe(@Nullable InscriberRecipe found) {
        return Ae2Machines.filter((InscriberBlockEntity) (Object) this, found);
    }
}
