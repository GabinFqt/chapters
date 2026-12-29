package com.gabinx.chapters.mixin.compat.emi;

import com.gabinx.chapters.compat.RecipeSlots;
import com.gabinx.chapters.compat.emi.EmiSlots;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.widget.SlotWidget;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** What a recipe slot draws, and its tooltip. */
@Mixin(targets = "dev.emi.emi.api.widget.SlotWidget", remap = false)
public abstract class SlotWidgetMixin {
    @Unique
    private EmiIngredient chapters$slot;
    @Unique
    private EmiIngredient chapters$shown;
    @Unique
    private long chapters$age;

    @Guards(value = "recipe slots of EMI that turn through the unlocked items only", display = true)
    @ModifyExpressionValue(
            method = "drawStack",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/emi/emi/api/widget/SlotWidget;getStack()Ldev/emi/emi/api/stack/EmiIngredient;"
            )
    )
    private EmiIngredient chapters$showUnlocked(EmiIngredient slot) {
        long now = RecipeSlots.age();
        if (this.chapters$slot != slot || this.chapters$age != now) {
            this.chapters$slot = slot;
            this.chapters$age = now;
            this.chapters$shown = EmiSlots.shown(slot);
        }
        return this.chapters$shown;
    }

    @Guards(value = "the unlocked items in the tooltip of a slot of EMI", display = true)
    @ModifyExpressionValue(
            method = "getTooltip",
            at = @At(value = "INVOKE", target = "Ldev/emi/emi/api/stack/EmiIngredient;getTooltip()Ljava/util/List;")
    )
    private List<ClientTooltipComponent> chapters$tellUnlocked(List<ClientTooltipComponent> lines) {
        return EmiSlots.tooltip(((SlotWidget) (Object) this).getStack(), lines);
    }
}
