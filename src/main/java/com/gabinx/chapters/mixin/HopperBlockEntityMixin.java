package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.InventoryAuditor;
import com.gabinx.chapters.hook.Guards;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A hopper takes any item that lies on it, whatever its pickup delay and its target. It leaves a stack that a lock threw
 * out of an inventory. Hopper minecarts come here too.
 */
@Mixin(HopperBlockEntity.class)
public abstract class HopperBlockEntityMixin {
    @Guards("keeping hoppers away from what a lock threw out of an inventory")
    @Inject(
            method = "addItem(Lnet/minecraft/world/Container;Lnet/minecraft/world/entity/item/ItemEntity;)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void chapters$leaveKeptStack(Container hopper, ItemEntity item, CallbackInfoReturnable<Boolean> cir) {
        if (InventoryAuditor.isKeptForOwner(item)) {
            cir.setReturnValue(false);
        }
    }
}
