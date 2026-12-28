package com.gabinx.chapters.mixin.compat.jei;

import com.gabinx.chapters.event.InventoryAuditor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * JEI's "+" button fills a grid from its own packets, without a container click. All of them end here, on the server
 * thread. Drop the locked stacks first, as for the recipe book: JEI then finds their slots empty.
 */
@Mixin(targets = "mezz.jei.common.transfer.BasicRecipeTransferHandlerServer", remap = false)
public abstract class BasicRecipeTransferHandlerServerMixin {
    @Inject(
        method = "setItemsWithResult(Lnet/minecraft/world/entity/player/Player;Ljava/util/List;Ljava/util/List;Ljava/util/List;ZZ)Z",
        at = @At("HEAD"),
        require = 0
    )
    private static void chapters$dropLockedBeforeTransfer(
        Player player, List<?> operations, List<?> craftingSlots, List<?> inventorySlots, boolean maxTransfer,
        boolean requireCompleteSets, CallbackInfoReturnable<Boolean> cir
    ) {
        if (player instanceof ServerPlayer serverPlayer) {
            InventoryAuditor.auditNow(serverPlayer);
        }
    }
}
