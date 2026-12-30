package com.gabinx.chapters.mixin.compat.jei;

import com.gabinx.chapters.compat.jei.JeiSlots;
import com.gabinx.chapters.hook.Guards;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if <26 {
import mezz.jei.api.ingredients.ITypedIngredient;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//?} else {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mezz.jei.api.ingredients.IIngredientRenderer;
*///?}

/** Not in JEI 19.19, whose grid has no method for one item. A locked item has its padlock there, and is not dark. */
@Mixin(targets = "mezz.jei.library.gui.ingredients.TagContentTooltipComponent", remap = false)
public abstract class TagContentTooltipComponentMixin {
    @Guards(value = "dark locked items in the tooltip of a slot of JEI", display = true)
    //? if <26 {
    @Inject(
            method = "drawIngredient(Lnet/minecraft/client/gui/GuiGraphics;Lmezz/jei/api/ingredients/ITypedIngredient;IIIZ)V",
            at = @At("TAIL")
    )
    private void chapters$darkenLocked(
            GuiGraphics graphics, ITypedIngredient<?> ingredient, int index, int x, int y, boolean hovered, CallbackInfo ci) {
        JeiSlots.darkenLocked(graphics, ingredient, x, y);
    //?} else {
    /*@WrapOperation(
            method = "drawIngredients",
            at = @At(
                    value = "INVOKE",
                    target = "Lmezz/jei/api/ingredients/IIngredientRenderer;render(Lnet/minecraft/client/gui/GuiGraphics;Ljava/lang/Object;)V"
            )
    )
    private void chapters$darkenLocked(
            IIngredientRenderer<?> renderer, GuiGraphics graphics, Object ingredient, Operation<Void> original) {
        original.call(renderer, graphics, ingredient);
        JeiSlots.darkenLocked(graphics, ingredient);
    *///?}
    }
}
