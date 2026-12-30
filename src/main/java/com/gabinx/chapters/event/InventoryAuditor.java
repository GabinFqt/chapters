package com.gabinx.chapters.event;

import com.gabinx.chapters.logic.InventoryPlan;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Looks for locked items in the slots that every player has, each second and when stages or locks change. */
public final class InventoryAuditor {
    /** Players who were given a locked item since their last tick. */
    private static final ServerState.Part<Set<UUID>> GIVEN = ServerState.part(HashSet::new);

    private InventoryAuditor() {
    }

    /**
     * From the hook: a slot of the inventory holds this now. The game says so when it tells the client, in the middle of
     * reading the slots, so the check waits for the end of this tick. It comes before anything that the player can answer:
     * the recipe book, the trade list and the "+" button of recipe viewers move stacks without a slot click.
     */
    public static void onSlotChanged(ServerPlayer player, ItemStack stack) {
        // Before the first check after a login, their stages may not be there yet.
        if (CarriedContainers.knows(player) && LockResolver.isRestricted(player, stack, Restriction.INVENTORY)) {
            GIVEN.get().add(player.getUUID());
        }
    }

    /**
     * Periodically drops locked items (e.g. after /give, loot, or stages changed without going through
     * {@link com.gabinx.chapters.api.ChaptersAPI#removeStage}).
     */
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        boolean given = GIVEN.get().remove(player.getUUID());
        if (player.tickCount % 20 != 0) {
            if (given) {
                auditNow(player);
            }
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
        if (book.hasNoItemOrFluidLocks() || LockResolver.isFree(player) || EffectiveStages.areOutOfReach()) {
            return;
        }
        Inventory inventory = player.getInventory();
        // The stack on the cursor is in no inventory slot: it goes last, at index carriedIndex.
        int carriedIndex = inventory.getContainerSize();
        ItemStack[] stacks = new ItemStack[carriedIndex + 1];
        List<ResourceLocation> slotIds = new ArrayList<>(stacks.length);
        for (int slot = 0; slot < stacks.length; slot++) {
            stacks[slot] = slot == carriedIndex ? player.containerMenu.getCarried() : inventory.getItem(slot);
            slotIds.add(itemId(stacks[slot]));
        }
        List<Integer> toDrop = InventoryPlan.slotsToDrop(
                slotIds,
                book,
                EffectiveStages.view(player),
                itemId -> LockResolver.bucketFluidId(BuiltInRegistries.ITEM.get(itemId)),
                slot -> stacks[slot]);
        // Named once, however many stacks leave: the last message would hide the others.
        ItemStack thrownOut = ItemStack.EMPTY;
        for (int slot : toDrop) {
            boolean carried = slot == carriedIndex;
            ItemStack stack = carried ? player.containerMenu.getCarried() : inventory.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            //? if <26 {
            boolean gone = LockedDrops.takeOut(player, carried
                    ? SlotAccess.of(player.containerMenu::getCarried, player.containerMenu::setCarried)
                    : SlotAccess.forContainer(inventory, slot));
            //?} else {
            /*boolean gone = LockedDrops.takeOut(player, carried
                    ? SlotAccess.of(player.containerMenu::getCarried, player.containerMenu::setCarried)
                    : SlotAccess.of(() -> inventory.getItem(slot), next -> inventory.setItem(slot, next)));
            *///?}
            if (gone && thrownOut.isEmpty()) {
                thrownOut = stack;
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
