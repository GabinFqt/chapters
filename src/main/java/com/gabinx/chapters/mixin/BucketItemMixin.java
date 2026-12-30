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

//? if >=26 {
/*import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;
*///?}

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
    //? if >=26 {
    /*@Guards("placing locked fluids with a bucket")
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void chapters$gateBucketUse(
        Level level,
        Player player,
        InteractionHand hand,
        CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (content != null && content != Fluids.EMPTY && LockResolver.isFluidLocked(player, content)) {
            LockMessages.fluid(player, content);
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    /^*
     * Hard gate at the moment vanilla would remove the fluid. Returning empty makes {@link BucketItem#use} fail.
     ^/
    *///?}
    @Guards("filling a bucket with a locked fluid, or in a locked structure")
    //? if <26 {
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
    //?} else {
    /*@WrapOperation(
        method = "use",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/BucketPickup;pickupBlock(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/item/ItemStack;"
        )
    )
    private ItemStack chapters$gateBucketPickup(
        BucketPickup instance,
        LivingEntity user,
        LevelAccessor level,
        BlockPos pos,
        BlockState state,
        Operation<ItemStack> original
    ) {
        if (user instanceof Player player) {
            Fluid fluid = state.getFluidState().getType();
            if (fluid != Fluids.EMPTY && LockResolver.isFluidLocked(player, fluid)) {
                LockMessages.fluid(player, fluid);
                return ItemStack.EMPTY;
            }
        }
        if (user instanceof Player player && StructureLockHandler.refusesBucket(player, pos, Restriction.BREAK)) {
    *///?}
            return ItemStack.EMPTY;
        }
        //? if <26 {
        if (StructureLockHandler.refusesBucket(player, pos, Restriction.BREAK)) {
            return ItemStack.EMPTY;
        }
        return original.call(block, player, level, pos, state);
        //?} else {
        /*return original.call(instance, user, level, pos, state);
        *///?}
    }

    @Guards("emptying a bucket of a locked fluid, or in a locked structure")
    //? if <26 {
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
    //?} else {
    /*@Inject(
        method = "emptyContents(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/item/ItemStack;)Z",
        at = @At("HEAD"),
        cancellable = true
    )
    private void chapters$gateBucketPlace(
        @Nullable LivingEntity user,
        Level level,
        BlockPos pos,
        @Nullable BlockHitResult hitResult,
        @Nullable ItemStack containerItem,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (!(user instanceof Player player)) {
            return;
        }
        if (content == null || content == Fluids.EMPTY) {
            return;
        }
        if (LockResolver.isFluidLocked(player, content)) {
            LockMessages.fluid(player, content);
    *///?}
            cir.setReturnValue(false);
        } else if (StructureLockHandler.refusesBucket(player, pos, Restriction.PLACE)) {
            cir.setReturnValue(false);
        }
    }
}
