package com.gabinx.chapters.mixin.compat.roughlyenoughitems;

import com.gabinx.chapters.compat.rei.ReiSlots;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import me.shedaniel.rei.api.client.gui.widgets.Slot;
import me.shedaniel.rei.api.client.gui.widgets.Tooltip;
import me.shedaniel.rei.api.common.entry.EntryStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** What a recipe slot shows, and its tooltip. The item list is made of the same widget, with one entry in each. */
@Mixin(targets = "me.shedaniel.rei.impl.client.gui.widget.EntryWidget", remap = false)
public abstract class EntryWidgetMixin {
    @ModifyReturnValue(method = "getCurrentEntry", at = @At("RETURN"))
    private EntryStack<?> chapters$showUnlocked(EntryStack<?> current) {
        return ReiSlots.shown((Slot) (Object) this, current);
    }

    @ModifyReturnValue(method = "getCurrentTooltip", at = @At("RETURN"))
    private Tooltip chapters$tellUnlocked(Tooltip tooltip) {
        return ReiSlots.tooltip((Slot) (Object) this, tooltip);
    }
}
