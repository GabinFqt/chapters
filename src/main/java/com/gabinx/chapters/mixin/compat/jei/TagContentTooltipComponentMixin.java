package com.gabinx.chapters.mixin.compat.jei;

import com.gabinx.chapters.compat.jei.JeiSlots;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mezz.jei.api.ingredients.IIngredientRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The grid of everything that a recipe slot of JEI accepts. */
@Mixin(targets = "mezz.jei.library.gui.ingredients.TagContentTooltipComponent", remap = false)
public abstract class TagContentTooltipComponentMixin {
    @Guards(value = "dark locked items in the tooltip of a slot of JEI", display = true)
    @WrapOperation(
            method = "drawIngredients",
            at = @At(
                    value = "INVOKE",
                    target = "Lmezz/jei/api/ingredients/IIngredientRenderer;render(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Ljava/lang/Object;)V"
            )
    )
    private void chapters$darkenLocked(
            IIngredientRenderer<?> renderer, GuiGraphicsExtractor graphics, Object ingredient, Operation<Void> original) {
        original.call(renderer, graphics, ingredient);
        JeiSlots.darkenLocked(graphics, ingredient);
    }
}
