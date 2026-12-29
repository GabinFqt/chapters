package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.BlockLockHandler;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.BaseFireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** NeoForge takes a refused fire away again, but the lighter stays worn. Here it is refused before it burns. */
@Mixin(FlintAndSteelItem.class)
public abstract class FlintAndSteelItemMixin {
    @Guards("refusing a locked fire before it burns (it still goes out at once, and the lighter is worn)")
    @ModifyExpressionValue(
            method = "useOn",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/BaseFireBlock;canBePlacedAt(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"
            )
    )
    private boolean chapters$refuseLockedFire(boolean fits, @Local(argsOnly = true) UseOnContext context) {
        if (!fits) {
            return false;
        }
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        return BlockLockHandler.mayPlace(
                context.getPlayer(), BaseFireBlock.getState(context.getLevel(), pos).getBlock());
    }
}
