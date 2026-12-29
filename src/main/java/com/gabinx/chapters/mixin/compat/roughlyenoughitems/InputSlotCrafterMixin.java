package com.gabinx.chapters.mixin.compat.roughlyenoughitems;

import com.gabinx.chapters.event.InventoryAuditor;
import com.gabinx.chapters.hook.Guards;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** REI's "+" button fills a grid from its own packets, without a container click. Same gap and same answer as for JEI. */
@Mixin(targets = "me.shedaniel.rei.impl.common.transfer.InputSlotCrafter", remap = false)
public abstract class InputSlotCrafterMixin {
    @Guards("filling a grid from REI with a locked item (the inventory check still runs every second)")
    @Inject(
        method = "fillInputSlots(Lnet/minecraft/server/level/ServerPlayer;Z)V",
        at = @At("HEAD")
    )
    private void chapters$dropLockedBeforeReiFill(ServerPlayer player, boolean hasShift, CallbackInfo ci) {
        InventoryAuditor.auditNow(player);
    }
}
