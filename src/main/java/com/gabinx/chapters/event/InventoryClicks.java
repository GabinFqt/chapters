package com.gabinx.chapters.event;

import com.gabinx.chapters.logic.InventoryPlan;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;

import java.util.Set;

/** Clicks in a menu that would move a locked item. */
public final class InventoryClicks {
    private InventoryClicks() {
    }

    /**
     * Whether a click would move a stack that {@code dropFromInventory} forces out: without this, a locked item could
     * go from a chest to a machine slot between two audits. Throwing it out of the menu stays possible, so a locked
     * item cannot clog a machine. Server only: the menu sync puts the client right after a refused click.
     */
    public static boolean refusesClick(
            AbstractContainerMenu menu, int slotId, int button, ContainerInput containerInput, Player clicker) {
        if (!(clicker instanceof ServerPlayer player)
                || StageManager.get().book().hasNoItemOrFluidLocks()
                || LockResolver.isFree(player)) {
            return false;
        }
        Set<Identifier> owned = EffectiveStages.view(player);
        Slot slot = slotId >= 0 && slotId < menu.slots.size() ? menu.getSlot(slotId) : null;
        ItemStack inSlot = slot != null ? slot.getItem() : ItemStack.EMPTY;
        ItemStack inHotbar = containerInput == ContainerInput.SWAP
                && (Inventory.isHotbarSlot(button) || button == Inventory.SLOT_OFFHAND)
                ? player.getInventory().getItem(button)
                : ItemStack.EMPTY;
        ItemStack carried = menu.getCarried();
        ItemStack fromBundle = containerInput == ContainerInput.PICKUP && button == 1 && slot != null
                ? takenOutOfBundle(inSlot, carried)
                : ItemStack.EMPTY;
        ItemStack locked = InventoryAuditor.isForcedOut(fromBundle, owned) ? fromBundle : InventoryPlan.lockedStackMoved(
                containerInput,
                slot != null,
                // A slot that never gives its item (ghost or filter slot) only shows it.
                InventoryAuditor.isForcedOut(inSlot, owned) && slot.mayPickup(player) ? inSlot : null,
                InventoryAuditor.isForcedOut(carried, owned) ? carried : null,
                InventoryAuditor.isForcedOut(inHotbar, owned) ? inHotbar : null);
        if (locked == null) {
            return false;
        }
        LockMessages.use(player, locked);
        return true;
    }

    /**
     * What a right click takes out of a bundle, into an empty slot or onto an empty cursor: the stack the player has
     * scrolled to in its tooltip, else the first one, like {@code BundleContents.Mutable#removeOne}.
     */
    private static ItemStack takenOutOfBundle(ItemStack inSlot, ItemStack carried) {
        if (inSlot.isEmpty() == carried.isEmpty()) {
            return ItemStack.EMPTY;
        }
        BundleContents contents = (carried.isEmpty() ? inSlot : carried).get(DataComponents.BUNDLE_CONTENTS);
        if (contents == null || contents.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int selected = contents.getSelectedItemIndex();
        return contents.items().get(selected >= 0 && selected < contents.size() ? selected : 0).create();
    }
}
