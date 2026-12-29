package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.InventoryAuditor;
import com.gabinx.chapters.hook.Guards;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The recipe book and the trade list move stacks from the inventory into a menu without a slot click. Drop the locked
 * ones first, or an item that has just been given could be spent before the next inventory drop.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Shadow
    public ServerPlayer player;

    /** After the switch to the server thread: the packet first arrives on a network thread. */
    @Guards("filling a crafting grid from the recipe book with a locked item (the inventory check still runs every second)")
    @Inject(
            method = "handlePlaceRecipe",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void chapters$dropLockedBeforeRecipe(CallbackInfo ci) {
        InventoryAuditor.auditNow(this.player);
    }

    /** Same moment as for the recipe book. */
    @Guards("paying a villager with a locked item from the trade list (the inventory check still runs every second)")
    @Inject(
            method = "handleSelectTrade",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void chapters$dropLockedBeforeTrade(CallbackInfo ci) {
        InventoryAuditor.auditNow(this.player);
    }
}
