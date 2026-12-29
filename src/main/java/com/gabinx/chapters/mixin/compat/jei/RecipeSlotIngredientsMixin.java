package com.gabinx.chapters.mixin.compat.jei;

import com.gabinx.chapters.compat.jei.JeiSlots;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** What a slot turns through. This class came after JEI 19.19: {@code RecipeSlotMixin} does the same before it. */
@Mixin(targets = "mezz.jei.library.gui.ingredients.RecipeSlotIngredients", remap = false)
public abstract class RecipeSlotIngredientsMixin {
    @Guards(value = "recipe slots of JEI that turn through the unlocked items only", display = true)
    @ModifyReturnValue(method = "getDisplayIngredients", at = @At("RETURN"))
    private List<?> chapters$showUnlocked(List<?> accepted) {
        return JeiSlots.shown(accepted);
    }
}
