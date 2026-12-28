package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.InventoryAuditor;
import com.gabinx.chapters.stage.ChemicalInteractionActor;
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
    private void chapters$beginChemicalActor(int slotId, int button, ContainerInput containerInput, Player player, CallbackInfo ci) {
        // Refused before the actor is set: the RETURN hook below does not run for a cancelled click.
        if (InventoryAuditor.refusesClick((AbstractContainerMenu) (Object) this, slotId, button, containerInput, player)) {
            ci.cancel();
            return;
        }
        ChemicalInteractionActor.set(player);
    }

    @Inject(
        method = "clicked(IILnet/minecraft/world/inventory/ContainerInput;Lnet/minecraft/world/entity/player/Player;)V",
        at = @At("RETURN")
    )
    private void chapters$endChemicalActor(int slotId, int button, ContainerInput containerInput, Player player, CallbackInfo ci) {
        ChemicalInteractionActor.clear();
    }
}
