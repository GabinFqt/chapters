package com.gabinx.chapters.mixin;

import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.LockResolver;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Supplier;

/**
 * The transfer itself does not know its player, so the methods that do hold them for its duration. A transfer calls
 * tanks of other mods, which can throw: the player must not stay the actor of what this thread does next, or pipes
 * would be judged against them.
 */
// NeoForge means to remove this helper. Mods still use it as long as it is there.
//? if <26 {
@Mixin(value = FluidUtil.class, remap = false)
public abstract class FluidUtilMixin {
//?} else {
/*@SuppressWarnings("removal")
@Mixin(value = FluidUtil.class, remap = false)
public abstract class FluidUtilMixin {
*///?}
    @Unique
    private static final ThreadLocal<Player> CHAPTERS_FLUID_ACTOR = new ThreadLocal<>();

    @Unique
    private static <T> T chapters$as(@Nullable Player player, Supplier<T> transfer) {
        Player outer = CHAPTERS_FLUID_ACTOR.get();
        CHAPTERS_FLUID_ACTOR.set(player);
        try {
            return transfer.get();
        } finally {
            if (outer == null) {
                CHAPTERS_FLUID_ACTOR.remove();
            } else {
                CHAPTERS_FLUID_ACTOR.set(outer);
            }
        }
    }

    @Guards("filling a container with a locked fluid from a tank")
    @WrapMethod(
        method = "tryFillContainer(Lnet/minecraft/world/item/ItemStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;ILnet/minecraft/world/entity/player/Player;Z)Lnet/neoforged/neoforge/fluids/FluidActionResult;"
    )
    private static FluidActionResult chapters$holdFillActor(
            ItemStack container,
            IFluidHandler fluidSource,
            int maxAmount,
            @Nullable Player player,
            boolean doFill,
            Operation<FluidActionResult> original
    ) {
        return chapters$as(player, () -> original.call(container, fluidSource, maxAmount, player, doFill));
    }

    @Guards("emptying a container of a locked fluid into a tank")
    @WrapMethod(
        method = "tryEmptyContainer(Lnet/minecraft/world/item/ItemStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;ILnet/minecraft/world/entity/player/Player;Z)Lnet/neoforged/neoforge/fluids/FluidActionResult;"
    )
    private static FluidActionResult chapters$holdEmptyActor(
            ItemStack container,
            IFluidHandler fluidDestination,
            int maxAmount,
            @Nullable Player player,
            boolean doDrain,
            Operation<FluidActionResult> original
    ) {
        return chapters$as(player, () -> original.call(container, fluidDestination, maxAmount, player, doDrain));
    }

    @Guards("placing a locked fluid from a container of another mod")
    @WrapMethod(
        method = "tryPlaceFluid(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/core/BlockPos;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;Lnet/neoforged/neoforge/fluids/FluidStack;)Z"
    )
    private static boolean chapters$gatePlaceFluid(
        @Nullable Player player,
        Level level,
        InteractionHand hand,
        BlockPos pos,
        IFluidHandler fluidSource,
        FluidStack resource,
        Operation<Boolean> original
    ) {
        if (chapters$isLocked(player, resource)) {
            return false;
        }
        return chapters$as(player, () -> original.call(player, level, hand, pos, fluidSource, resource));
    }

    @Guards("moving a locked fluid between a container and a tank")
    @WrapOperation(
        method = "tryFluidTransfer(Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;IZ)Lnet/neoforged/neoforge/fluids/FluidStack;",
        at = @At(
            value = "INVOKE",
            target = "Lnet/neoforged/neoforge/fluids/FluidUtil;tryFluidTransfer_Internal(Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;Lnet/neoforged/neoforge/fluids/FluidStack;Z)Lnet/neoforged/neoforge/fluids/FluidStack;"
        )
    )
    private static FluidStack chapters$blockTransferByAmount(
        IFluidHandler fluidDestination,
        IFluidHandler fluidSource,
        FluidStack drainable,
        boolean doTransfer,
        Operation<FluidStack> original
    ) {
        return chapters$isLocked(CHAPTERS_FLUID_ACTOR.get(), drainable)
                ? FluidStack.EMPTY
                : original.call(fluidDestination, fluidSource, drainable, doTransfer);
    }

    @Guards("moving an exact amount of a locked fluid between a container and a tank")
    @WrapOperation(
        method = "tryFluidTransfer(Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;Lnet/neoforged/neoforge/fluids/FluidStack;Z)Lnet/neoforged/neoforge/fluids/FluidStack;",
        at = @At(
            value = "INVOKE",
            target = "Lnet/neoforged/neoforge/fluids/FluidUtil;tryFluidTransfer_Internal(Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;Lnet/neoforged/neoforge/fluids/FluidStack;Z)Lnet/neoforged/neoforge/fluids/FluidStack;"
        )
    )
    private static FluidStack chapters$blockTransferByStack(
        IFluidHandler fluidDestination,
        IFluidHandler fluidSource,
        FluidStack drainable,
        boolean doTransfer,
        Operation<FluidStack> original
    ) {
        return chapters$isLocked(CHAPTERS_FLUID_ACTOR.get(), drainable)
                ? FluidStack.EMPTY
                : original.call(fluidDestination, fluidSource, drainable, doTransfer);
    }

    @Unique
    private static boolean chapters$isLocked(@Nullable Player player, FluidStack fluid) {
        if (fluid.isEmpty()
                || !(player instanceof ServerPlayer serverPlayer)
                || LockResolver.isFree(player)
                || !LockResolver.isFluidRestricted(serverPlayer, fluid, Restriction.TRANSFER)) {
            return false;
        }
        LockMessages.fluid(serverPlayer, fluid.getFluid());
        return true;
    }
}
