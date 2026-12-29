package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.StructureLockHandler;
import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.LockResolver;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla buckets do not go through {@code FluidUtil}. Gate the item itself on {@code preventTransfer}, on both sides:
 * the server does not send the hand back after a refused use, so a client that predicted a success would keep a bucket
 * that does not exist.
 */
@Mixin(BucketItem.class)
public abstract class BucketItemMixin {
    @Shadow
    @Final
    public Fluid content;

    /** An empty answer is how a block says that it gives no fluid: {@code BucketItem#use} then fails. */
    @Guards("filling a bucket with a locked fluid, or in a locked structure")
    @WrapOperation(
            method = "use",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/BucketPickup;pickupBlock(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/item/ItemStack;"
            )
    )
    private ItemStack chapters$blockFill(
            BucketPickup block,
            Player player,
            LevelAccessor level,
            BlockPos pos,
            BlockState state,
            Operation<ItemStack> original
    ) {
        if (LockResolver.isFluidLocked(player, state.getFluidState().getType())) {
            LockMessages.fluid(player, state.getFluidState().getType());
            return ItemStack.EMPTY;
        }
        if (StructureLockHandler.refusesBucket(player, pos, Restriction.BREAK)) {
            return ItemStack.EMPTY;
        }
        return original.call(block, player, level, pos, state);
    }

    @Guards("emptying a bucket of a locked fluid, or in a locked structure")
    @Inject(
            method = "emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private void chapters$blockEmpty(
            Player player,
            Level level,
            BlockPos pos,
            BlockHitResult hitResult,
            ItemStack container,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (LockResolver.isFluidLocked(player, this.content)) {
            LockMessages.fluid(player, this.content);
            cir.setReturnValue(false);
        } else if (StructureLockHandler.refusesBucket(player, pos, Restriction.PLACE)) {
            cir.setReturnValue(false);
        }
    }
}
