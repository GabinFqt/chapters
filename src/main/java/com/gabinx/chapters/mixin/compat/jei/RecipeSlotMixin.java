package com.gabinx.chapters.mixin.compat.jei;

import com.gabinx.chapters.compat.jei.JeiSlots;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** A recipe slot of JEI and its tooltip. */
@Mixin(targets = "mezz.jei.library.gui.ingredients.RecipeSlot", remap = false)
public abstract class RecipeSlotMixin {
    @Guards(value = "recipe slots of JEI that turn through the unlocked items only", display = true)
    @ModifyArg(
            method = "getDisplayedIngredient",
            at = @At(
                    value = "INVOKE",
                    target = "Lmezz/jei/library/gui/ingredients/ICycler;getCycled(Ljava/util/List;)Ljava/util/Optional;"
            )
    )
    private List<?> chapters$showUnlocked(List<?> accepted) {
        return JeiSlots.shown(accepted);
    }

    @Guards(value = "the items that a slot of JEI accepts, with the locked ones last", display = true)
    @ModifyReturnValue(method = "getVisibleIngredients", at = @At("RETURN"))
    private List<?> chapters$sortCandidates(List<?> accepted) {
        return JeiSlots.sorted(accepted);
    }

    @Guards(value = "how many of the items that a slot of JEI accepts are unlocked", display = true)
    @Inject(
            method = "addIngredientsToTooltip",
            at = @At(
                    value = "INVOKE",
                    target = "Lmezz/jei/api/gui/builder/ITooltipBuilder;add(Lnet/minecraft/world/inventory/tooltip/TooltipComponent;)V"
            )
    )
    private void chapters$countUnlocked(CallbackInfo ci, @Local(argsOnly = true) ITooltipBuilder tooltip, @Local List<?> accepted) {
        JeiSlots.addCount(tooltip, accepted);
    }
}
