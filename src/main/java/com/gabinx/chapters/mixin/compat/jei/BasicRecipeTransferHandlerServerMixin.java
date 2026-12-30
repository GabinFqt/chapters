package com.gabinx.chapters.mixin.compat.jei;

import com.gabinx.chapters.event.InventoryAuditor;
import com.gabinx.chapters.hook.Guards;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * JEI's "+" button fills a grid from its own packets, without a container click. All of them end here, on the server
 * thread. Drop the locked stacks first, as for the recipe book: JEI then finds their slots empty.
 */
@Mixin(targets = "mezz.jei.common.transfer.BasicRecipeTransferHandlerServer", remap = false)
public abstract class BasicRecipeTransferHandlerServerMixin {
    /** The first name is the one since JEI 19.52. A variable, because the two methods do not return the same type. */
    @Guards("filling a grid from JEI with a locked item (the inventory check still runs every second)")
    //? if <26 {
    @ModifyVariable(method = {"setItemsWithResult", "setItems"}, at = @At("HEAD"), argsOnly = true)
    private static Player chapters$dropLockedBeforeTransfer(Player player) {
    //?} else {
    /*@ModifyVariable(method = "calculateRequiredTransfers", at = @At("HEAD"), argsOnly = true)
    private static Player chapters$dropLockedBeforeTransfer(Player player) {
    *///?}
        if (player instanceof ServerPlayer serverPlayer) {
            InventoryAuditor.auditNow(serverPlayer);
        }
        return player;
    }
}
