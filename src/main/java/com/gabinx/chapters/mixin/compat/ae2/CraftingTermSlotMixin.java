package com.gabinx.chapters.mixin.compat.ae2;

import appeng.helpers.ICraftingGridMenu;
import appeng.helpers.InventoryAction;
import com.gabinx.chapters.event.CraftingHandler;
import com.gabinx.chapters.hook.Guards;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The result slot of the crafting terminals, wireless ones too. The terminal refills its grid from the network while it
 * crafts, so what {@link CraftingHandler#onCrafted} does afterwards would cost the player the ingredients.
 */
@Mixin(targets = "appeng.menu.slot.CraftingTermSlot", remap = false)
public abstract class CraftingTermSlotMixin {
    @Guards("refusing a locked craft in an AE2 terminal before it takes the ingredients (its output is still taken away)")
    @Inject(method = "doClick", at = @At("HEAD"), cancellable = true)
    private void chapters$refuseLockedCraft(InventoryAction action, Player player, CallbackInfo ci) {
        if (player.containerMenu instanceof ICraftingGridMenu terminal
                && CraftingHandler.refusesCraft(
                        player, ((Slot) (Object) this).getItem(), terminal.getCraftingMatrix().toContainer())) {
            ci.cancel();
        }
    }
}
