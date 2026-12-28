package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.CraftingHandler;
import com.gabinx.chapters.event.InventoryAuditor;
import com.gabinx.chapters.stage.ChemicalInteractionActor;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuMixin {
    @Inject(
        method = "clicked(IILnet/minecraft/world/inventory/ContainerInput;Lnet/minecraft/world/entity/player/Player;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void chapters$refuseLockedClick(int slotId, int button, ContainerInput containerInput, Player player, CallbackInfo ci) {
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        if (InventoryAuditor.refusesClick(menu, slotId, button, containerInput, player)
                || CraftingHandler.refusesTake(menu, slotId, containerInput, player)) {
            ci.cancel();
        }
    }

    @WrapOperation(
        method = "clicked(IILnet/minecraft/world/inventory/ContainerInput;Lnet/minecraft/world/entity/player/Player;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;doClick(IILnet/minecraft/world/inventory/ContainerInput;Lnet/minecraft/world/entity/player/Player;)V"
        )
    )
    private void chapters$holdChemicalActor(
        AbstractContainerMenu menu, int slotId, int button, ContainerInput containerInput, Player player, Operation<Void> original
    ) {
        Player outer = ChemicalInteractionActor.get();
        ChemicalInteractionActor.set(player);
        try {
            original.call(menu, slotId, button, containerInput, player);
        } finally {
            // A click can throw, and a mod can catch it: the player must not stay the actor of what the server does next.
            ChemicalInteractionActor.set(outer);
        }
    }
}
