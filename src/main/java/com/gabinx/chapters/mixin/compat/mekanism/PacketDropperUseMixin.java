package com.gabinx.chapters.mixin.compat.mekanism;

import com.gabinx.chapters.compat.mekanism.ChemicalGate;
import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.LockResolver;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.fluid.IExtendedFluidTank;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The gauge dropper moves a chemical or a fluid from its own packet, without a container click. Dumping a tank goes
 * another way and stays allowed: it gives the player nothing.
 */
@Mixin(targets = "mekanism.common.network.to_server.PacketDropperUse", remap = false)
public abstract class PacketDropperUseMixin {
    @Guards("moving a locked chemical with the Gauge Dropper")
    @Inject(
        method = "transferBetweenTanks(Lmekanism/api/chemical/IChemicalTank;Lmekanism/api/chemical/IChemicalTank;Lnet/minecraft/world/entity/player/Player;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void chapters$refuseChemical(IChemicalTank from, IChemicalTank to, Player player, CallbackInfo ci) {
        if (ChemicalGate.refuses(player, from.getStack())) {
            ci.cancel();
        }
    }

    @Guards("moving a locked fluid with the Gauge Dropper")
    @Inject(
        method = "transferBetweenTanks(Lmekanism/api/fluid/IExtendedFluidTank;Lmekanism/api/fluid/IExtendedFluidTank;Lnet/minecraft/world/entity/player/Player;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void chapters$refuseFluid(IExtendedFluidTank from, IExtendedFluidTank to, Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer
                && !LockResolver.isFree(player)
                && LockResolver.isFluidRestricted(serverPlayer, from.getFluid(), Restriction.TRANSFER)) {
            LockMessages.fluid(serverPlayer, from.getFluid().getFluid());
            ci.cancel();
        }
    }
}
