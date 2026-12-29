package com.gabinx.chapters.mixin.compat.emi;

import com.gabinx.chapters.event.InventoryAuditor;
import com.gabinx.chapters.hook.Guards;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** EMI fills a grid from its own packet, without a container click. Same gap and same answer as for JEI. */
@Mixin(targets = "dev.emi.emi.network.FillRecipeC2SPacket", remap = false)
public abstract class FillRecipeC2SPacketMixin {
    @Guards("filling a grid from EMI with a locked item (the inventory check still runs every second)")
    @Inject(
        method = "apply(Lnet/minecraft/world/entity/player/Player;)V",
        at = @At("HEAD")
    )
    private void chapters$dropLockedBeforeFill(Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer) {
            InventoryAuditor.auditNow(serverPlayer);
        }
    }
}
