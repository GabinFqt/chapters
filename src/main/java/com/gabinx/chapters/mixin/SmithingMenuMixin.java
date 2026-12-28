package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.Exemptions;
import com.gabinx.chapters.stage.StationGate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SmithingMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No event fires when a smithing table works out its result. */
@Mixin(SmithingMenu.class)
public abstract class SmithingMenuMixin extends ItemCombinerMenu {
    private SmithingMenuMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access) {
        super(type, id, inventory, access);
    }

    @Inject(method = "createResult", at = @At("RETURN"), require = 0)
    private void chapters$hideLockedResult(CallbackInfo ci) {
        if (this.player instanceof ServerPlayer serverPlayer && !Exemptions.isFree(serverPlayer)) {
            StationGate.clearLockedResult(serverPlayer, this, getResultSlot());
        }
    }
}
