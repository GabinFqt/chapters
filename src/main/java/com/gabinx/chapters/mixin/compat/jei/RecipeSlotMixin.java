package com.gabinx.chapters.mixin.compat.jei;

import com.gabinx.chapters.compat.jei.JeiSlots;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

//? if <26 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.ingredients.ITypedIngredient;
//?} else {
/*import com.llamalad7.mixinextras.sugar.Local;
*///?}

/** A slot and its tooltip, in the two shapes that JEI gave them. Of each pair, one finds its place. */
@Mixin(targets = "mezz.jei.library.gui.ingredients.RecipeSlot", remap = false)
public abstract class RecipeSlotMixin {
    /** JEI 19.19. */
    @Guards(value = "recipe slots of JEI that turn through the unlocked items only", display = true)
    //? if <26 {
    @ModifyArg(
            method = "getDisplayedIngredient",
            at = @At(
                    value = "INVOKE",
                    target = "Lmezz/jei/library/gui/ingredients/ICycler;getCycled(Ljava/util/List;)Ljava/util/Optional;"
            )
    )
    private List<?> chapters$showUnlockedBefore(List<?> accepted) {
    //?} else {
    /*@ModifyArg(
            method = "getDisplayedIngredient",
            at = @At(
                    value = "INVOKE",
                    target = "Lmezz/jei/library/gui/ingredients/ICycler;getCycled(Ljava/util/List;)Ljava/util/Optional;"
            )
    )
    private List<?> chapters$showUnlocked(List<?> accepted) {
    *///?}
        return JeiSlots.shown(accepted);
    }

    /** JEI 19.76. */
    @Guards(value = "the items that a slot of JEI accepts, with the locked ones last", display = true)
    //? if <26 {
    @ModifyReturnValue(method = "getVisibleCandidates", at = @At("RETURN"))
    private List<?> chapters$sortCandidates(List<?> accepted) {
    //?} else {
    /*@ModifyReturnValue(method = "getVisibleIngredients", at = @At("RETURN"))
    private List<?> chapters$sortCandidates(List<?> accepted) {
    *///?}
        return JeiSlots.sorted(accepted);
    }

    /** JEI 19.19. */
    //? if <26 {
    @Guards(value = "the items that a slot of JEI accepts, with the locked ones last", display = true)
    @ModifyExpressionValue(
            method = "addIngredientsToTooltip",
            at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;toList()Ljava/util/List;")
    )
    private List<?> chapters$sortCandidatesBefore(List<?> accepted) {
        return JeiSlots.sorted(accepted);
    }

    /** JEI 19.76. */
    //?}
    @Guards(value = "how many of the items that a slot of JEI accepts are unlocked", display = true)
    //? if <26 {
    @Inject(
            method = "addIngredientTooltip",
            at = @At(
                    value = "INVOKE",
                    target = "Lmezz/jei/library/gui/ingredients/RecipeSlot;addIngredientGridToTooltip(Lmezz/jei/api/gui/builder/ITooltipBuilder;Lmezz/jei/library/gui/ingredients/RecipeSlot$TooltipData;)V"
            )
    )
    private void chapters$countUnlocked(ITooltipBuilder tooltip, ITypedIngredient<?> shown, CallbackInfo ci) {
        JeiSlots.addCount(tooltip, ((IRecipeSlotView) this).getDisplayedIngredients().toList());
    }

    /** JEI 19.19. */
    @Guards(value = "how many of the items that a slot of JEI accepts are unlocked", display = true)
    @Inject(method = "addIngredientsToTooltip", at = @At("HEAD"))
    private void chapters$countUnlockedBefore(ITooltipBuilder tooltip, ITypedIngredient<?> shown, CallbackInfo ci) {
        JeiSlots.addCount(tooltip, ((IRecipeSlotView) this).getIngredients(shown.getType()).toList());
    //?} else {
    /*@Inject(
            method = "addIngredientsToTooltip",
            at = @At(
                    value = "INVOKE",
                    target = "Lmezz/jei/api/gui/builder/ITooltipBuilder;add(Lnet/minecraft/world/inventory/tooltip/TooltipComponent;)V"
            )
    )
    private void chapters$countUnlocked(CallbackInfo ci, @Local(argsOnly = true) ITooltipBuilder tooltip, @Local List<?> accepted) {
        JeiSlots.addCount(tooltip, accepted);
    *///?}
    }
}
