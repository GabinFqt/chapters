package com.gabinx.chapters.mixin;

import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.message.LockedGrids;
import com.gabinx.chapters.stage.EnchantmentGate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >=26 {
/*import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
*///?}

/** The anvil event comes before the game works out the result, so it cannot tell what the result carries. */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin extends ItemCombinerMenu {
    //? if <26 {
    private AnvilMenuMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access) {
        super(type, id, inventory, access);
    //?} else {
    /*private AnvilMenuMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access,
            ItemCombinerMenuSlotDefinition slots) {
        super(type, id, inventory, access, slots);
    *///?}
    }

    @Guards("locked enchantments on the anvil")
    @Inject(method = "createResult", at = @At("RETURN"))
    private void chapters$refuseLockedEnchantment(CallbackInfo ci) {
        if (this.player instanceof ServerPlayer serverPlayer) {
            LockedGrids.changed(serverPlayer);
            ItemStack refused = EnchantmentGate.clearLockedResult(serverPlayer, this, getResultSlot());
            if (!refused.isEmpty()) {
                LockedGrids.refused(serverPlayer, this, refused, null);
            }
        }
    }
}
