package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.BlockLockHandler;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge asks nobody before a client places a block, nor when an item places one without a click on a block, like a
 * lily pad. Both pass here, with the block that would really stand there. Its event on the server covers the rest.
 */
@Mixin(BlockItem.class)
public abstract class BlockItemMixin {
    /** No state means that the block does not fit. */
    @Nullable
    @ModifyExpressionValue(
            method = "place",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/BlockItem;getPlacementState(Lnet/minecraft/world/item/context/BlockPlaceContext;)Lnet/minecraft/world/level/block/state/BlockState;"
            ),
            require = 0
    )
    private BlockState chapters$refuseLockedBlock(
            @Nullable BlockState state, @Local(argsOnly = true) BlockPlaceContext context) {
        return state == null || BlockLockHandler.mayPlace(context.getPlayer(), state.getBlock()) ? state : null;
    }
}
