package com.gabinx.chapters.mixin.compat.mekanism;

import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.LockResolver;
import mekanism.api.fluid.IExtendedFluidTank;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A right click on a Mekanism tank with a bucket or a tank item. It does not go through NeoForge's {@link FluidUtil}. */
@Mixin(targets = "mekanism.common.util.FluidUtils", remap = false)
public abstract class FluidUtilsMixin {
    @Guards("using a bucket or another container with a locked fluid on a Mekanism tank")
    @Inject(method = "handleTankInteraction", at = @At("HEAD"), cancellable = true)
    private static void chapters$refuseLockedFluid(
            Player player, InteractionHand hand, ItemStack held, IExtendedFluidTank tank, CallbackInfoReturnable<Boolean> cir
    ) {
        if (!(player instanceof ServerPlayer serverPlayer) || LockResolver.isFree(player)) {
            return;
        }
        // A tank that is not empty only exchanges its own fluid.
        FluidStack moved = tank.isEmpty() ? FluidUtil.getFluidContained(held).orElse(FluidStack.EMPTY) : tank.getFluid();
        if (LockResolver.isFluidRestricted(serverPlayer, moved, Restriction.TRANSFER)) {
            LockMessages.fluid(serverPlayer, moved.getFluid());
            cir.setReturnValue(false);
        }
    }
}
