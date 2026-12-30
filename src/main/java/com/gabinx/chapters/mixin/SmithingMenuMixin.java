package com.gabinx.chapters.mixin;

import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.message.LockedGrids;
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

//? if >=26 {
/*import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
*///?}

/** No event fires when a smithing table works out its result. */
@Mixin(SmithingMenu.class)
public abstract class SmithingMenuMixin extends ItemCombinerMenu {
    //? if <26 {
    private SmithingMenuMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access) {
        super(type, id, inventory, access);
    //?} else {
    /*private SmithingMenuMixin(
            MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access, ItemCombinerMenuSlotDefinition slots) {
        super(type, id, inventory, access, slots);
    *///?}
    }

    @Guards("locked recipes in the smithing table")
    @Inject(method = "createResult", at = @At("RETURN"))
    private void chapters$hideLockedResult(CallbackInfo ci) {
        if (this.player instanceof ServerPlayer serverPlayer) {
            LockedGrids.clearLockedStation(serverPlayer, this, getResultSlot());
        }
    }
}
