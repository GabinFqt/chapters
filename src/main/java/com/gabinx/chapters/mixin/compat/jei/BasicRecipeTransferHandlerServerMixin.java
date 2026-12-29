package com.gabinx.chapters.mixin.compat.jei;

import com.gabinx.chapters.event.InventoryAuditor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * JEI's "+" button fills a grid from its own packets, without a container click. All of them end here, on the server
 * thread, in every JEI 29: the public method they call is not the same one in all of them. Drop the locked stacks first, as for the recipe book: JEI then finds their slots empty.
 */
@Mixin(targets = "mezz.jei.common.transfer.BasicRecipeTransferHandlerServer", remap = false)
public abstract class BasicRecipeTransferHandlerServerMixin {
    @ModifyVariable(method = "calculateRequiredTransfers", at = @At("HEAD"), argsOnly = true)
    private static Player chapters$dropLockedBeforeTransfer(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            InventoryAuditor.auditNow(serverPlayer);
        }
        return player;
    }
}
