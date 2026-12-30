package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.InventoryAuditor;
import com.gabinx.chapters.event.StageTriggers;
import com.gabinx.chapters.hook.Guards;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The game says here that a slot of the inventory has changed, for its own advancements. No event covers all the ways
 * an item comes in: picked up, crafted, traded, out of a chest, from a quest or a command.
 */
@Mixin(InventoryChangeTrigger.class)
public abstract class InventoryChangeTriggerMixin {
    @Guards("stages that an item gives, and throwing a locked item out at once (the inventory check still runs every second)")
    @Inject(
            method = "trigger(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("HEAD")
    )
    private void chapters$onItem(ServerPlayer player, Inventory inventory, ItemStack stack, CallbackInfo ci) {
        // First, because the item may bring the stage that it needs.
        StageTriggers.onItem(player, stack);
        InventoryAuditor.onSlotChanged(player, stack);
    }
}
