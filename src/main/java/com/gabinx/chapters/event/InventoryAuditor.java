package com.gabinx.chapters.event;

import com.gabinx.chapters.logic.InventoryPlan;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Looks for locked items in the slots that every player has, each second and when stages or locks change. */
public final class InventoryAuditor {
    private InventoryAuditor() {
    }

    /**
     * Periodically drops locked items (e.g. after /give, loot, or stages changed without going through
     * {@link com.gabinx.chapters.api.ChaptersAPI#removeStage}).
     */
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.tickCount % 20 != 0) {
            return;
        }
        // The first check after a login is a full one. Not at the login itself: a team may still be loading.
        if (CarriedContainers.knows(player)) {
            auditNow(player);
            CarriedContainers.checkChanged(player);
        } else {
            auditAll(player);
            DimensionHandler.auditNow(player);
        }
    }

    /** Back in survival, the locks hold again: the next check is a full one, like after a login. */
    public static void onGameModeChange(PlayerEvent.PlayerChangeGameModeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CarriedContainers.forget(player);
        }
    }

    /**
     * After a login, and when the stages of the player or the locks have changed: also looks where nothing can have
     * changed since the last time, or where another event tells about a change.
     */
    static void auditAll(ServerPlayer player) {
        auditNow(player);
        ExtraSlotAudit.audit(player);
        CarriedContainers.checkAll(player);
        ReturnedItems.giveBack(player);
    }

    public static void auditNow(ServerPlayer player) {
        StageBook book = StageManager.get().book();
        if (book.hasNoItemOrFluidLocks() || LockResolver.isFree(player)) {
            return;
        }
        Inventory inventory = player.getInventory();
        // The stack on the cursor is in no inventory slot: it goes last, at index carriedIndex.
        int carriedIndex = inventory.getContainerSize();
        List<ResourceLocation> slotIds = new ArrayList<>(carriedIndex + 1);
        for (int slot = 0; slot < carriedIndex; slot++) {
            slotIds.add(itemId(inventory.getItem(slot)));
        }
        slotIds.add(itemId(player.containerMenu.getCarried()));
        List<Integer> toDrop = InventoryPlan.slotsToDrop(
                slotIds,
                book,
                EffectiveStages.view(player),
                itemId -> LockResolver.bucketFluidId(BuiltInRegistries.ITEM.get(itemId)),
                slot -> slot == carriedIndex ? player.containerMenu.getCarried() : inventory.getItem(slot));
        // Named once, however many stacks leave: the last message would hide the others.
        ItemStack thrownOut = ItemStack.EMPTY;
        for (int slot : toDrop) {
            boolean carried = slot == carriedIndex;
            ItemStack stack = carried ? player.containerMenu.getCarried() : inventory.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack drop = stack.copy();
            if (carried) {
                player.containerMenu.setCarried(ItemStack.EMPTY);
            } else {
                inventory.setItem(slot, ItemStack.EMPTY);
            }
            ItemStack kind = drop.copy();
            ItemStack left = LockedDrops.drop(player, drop);
            if (left.isEmpty()) {
                thrownOut = thrownOut.isEmpty() ? kind : thrownOut;
                continue;
            }
            if (carried && player.containerMenu.getCarried().isEmpty()) {
                player.containerMenu.setCarried(left);
            } else if (!carried && inventory.getItem(slot).isEmpty()) {
                inventory.setItem(slot, left);
            } else {
                // Whoever refused the throw has already put a part of the stack back into this slot.
                LockedDrops.returnLeftover(player, left);
            }
        }
        if (!thrownOut.isEmpty()) {
            LockMessages.thrownOut(player, thrownOut);
        }
        // An item the player may keep can still be worn when its stage is removed: no equipment event tells us.
        ItemUseHandler.takeOffLocked(player);
    }

    /** Whether {@code dropFromInventory} takes the stack away from a player with these stages. */
    static boolean isForcedOut(ItemStack stack, Set<ResourceLocation> owned) {
        return !stack.isEmpty() && LockResolver.isItemRestricted(stack, owned, Restriction.INVENTORY);
    }

    private static ResourceLocation itemId(ItemStack stack) {
        return stack.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(stack.getItem());
    }
}
