/*!stonecutter-disabled
package com.gabinx.chapters.mixin;

import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageManager;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.resource.ResourceStack;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

/^*
 * NeoForge's newer fluid helper, next to the older one of {@link FluidUtilMixin}. Every method here is told its player,
 * so nothing has to be remembered during a transfer, and a pipe comes without one.
 ^/
@Mixin(value = FluidUtil.class, remap = false)
public abstract class TransferFluidUtilMixin {
    /^* Between a tank and the held container. A tank with several fluids still gives those that are not locked. ^/
    @Guards("moving a locked fluid between a container and a tank that uses the newer fluid helper")
    @WrapOperation(
        method = "moveWithSound",
        at = @At(
            value = "INVOKE",
            target = "Lnet/neoforged/neoforge/transfer/ResourceHandlerUtil;moveFirst(Lnet/neoforged/neoforge/transfer/ResourceHandler;Lnet/neoforged/neoforge/transfer/ResourceHandler;Ljava/util/function/Predicate;ILnet/neoforged/neoforge/transfer/transaction/TransactionContext;)Lnet/neoforged/neoforge/transfer/resource/ResourceStack;"
        )
    )
    private static ResourceStack<FluidResource> chapters$skipLockedFluids(
        ResourceHandler<FluidResource> from,
        ResourceHandler<FluidResource> to,
        Predicate<FluidResource> filter,
        int amount,
        @Nullable TransactionContext transaction,
        Operation<ResourceStack<FluidResource>> original,
        ResourceHandler<FluidResource> outerFrom,
        ResourceHandler<FluidResource> outerTo,
        Level level,
        @Nullable BlockPos pos,
        @Nullable Player player
    ) {
        Predicate<FluidResource> allowed = chapters$mayBeLocked(player)
                ? fluid -> filter.test(fluid) && !chapters$isLocked(player, fluid.getFluid())
                : filter;
        return original.call(from, to, allowed, amount, transaction);
    }

    @Guards("taking a locked fluid from the world with a container of another mod")
    @Inject(
        method = "tryPickupFluid(Lnet/neoforged/neoforge/transfer/ResourceHandler;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/BucketPickup;Lnet/neoforged/neoforge/transfer/transaction/TransactionContext;)Lnet/neoforged/neoforge/fluids/FluidStack;",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void chapters$gateWorldPickup(
        ResourceHandler<FluidResource> destination, @Nullable Player player, Level level, BlockPos pos,
        BucketPickup bucketPickup, @Nullable TransactionContext transaction, CallbackInfoReturnable<FluidStack> cir
    ) {
        if (chapters$mayBeLocked(player) && chapters$isLocked(player, level.getFluidState(pos).getType())) {
            cir.setReturnValue(FluidStack.EMPTY);
        }
    }

    @Guards("placing a locked fluid with a container of another mod")
    @Inject(
        method = "tryPlaceFluid(Lnet/neoforged/neoforge/transfer/fluid/FluidResource;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;ZLnet/neoforged/neoforge/transfer/transaction/TransactionContext;)Z",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void chapters$gateWorldPlace(
        FluidResource resource, @Nullable Player player, Level level, BlockPos pos, boolean validatePlaced,
        @Nullable TransactionContext transaction, CallbackInfoReturnable<Boolean> cir
    ) {
        if (chapters$mayBeLocked(player) && chapters$isLocked(player, resource.getFluid())) {
            cir.setReturnValue(false);
        }
    }

    @Unique
    private static boolean chapters$mayBeLocked(@Nullable Player player) {
        return player instanceof ServerPlayer
                && !StageManager.get().book().index().stages(ContentKind.FLUID).isEmpty();
    }

    @Unique
    private static boolean chapters$isLocked(Player player, Fluid fluid) {
        if (fluid == Fluids.EMPTY
                || !(player instanceof ServerPlayer serverPlayer)
                || !LockResolver.isFluidRestricted(
                        serverPlayer, new FluidStack(fluid, FluidType.BUCKET_VOLUME), Restriction.TRANSFER)) {
            return false;
        }
        LockMessages.fluid(serverPlayer, fluid);
        return true;
    }
}
*/
