package com.gabinx.chapters.event;

import com.gabinx.chapters.api.extension.ExtraSlots;
import com.gabinx.chapters.logic.InventoryPlan;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.Extensions;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

// The older kind of item handler is the one of ExtraSlots.
@SuppressWarnings("removal")
public final class InventoryAuditor {
    /** Mark in the entity data of a stack this class has dropped. */
    private static final String DROPPED_BY_LOCK = "chapters:dropped_by_lock";

    /** Many mods read this mark of an item on the ground: their magnets leave it there. */
    private static final String NO_MAGNET = "PreventRemoteMovement";

    /**
     * Around one place, whoever they wait for. With {@link WaitingStacks#MAX_FOR_PLAYER} it says when stacks go to
     * {@link ReturnedItems} instead.
     */
    private static final int MAX_AROUND = 128;

    private InventoryAuditor() {
    }

    static List<IItemHandlerModifiable> extraSlots(ServerPlayer player) {
        List<IItemHandlerModifiable> all = new ArrayList<>();
        for (ExtraSlots slots : Extensions.slots()) {
            all.addAll(slots.of(player));
        }
        return all;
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
        auditExtraSlots(player);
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
        List<Identifier> slotIds = new ArrayList<>(carriedIndex + 1);
        for (int slot = 0; slot < carriedIndex; slot++) {
            slotIds.add(itemId(inventory.getItem(slot)));
        }
        slotIds.add(itemId(player.containerMenu.getCarried()));
        List<Integer> toDrop = InventoryPlan.slotsToDrop(
                slotIds,
                book,
                EffectiveStages.view(player),
                itemId -> LockResolver.bucketFluidId(BuiltInRegistries.ITEM.getValue(itemId)),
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
            ItemStack left = dropLocked(player, drop);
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
                returnLeftover(player, left);
            }
        }
        if (!thrownOut.isEmpty()) {
            LockMessages.thrownOut(player, thrownOut);
        }
        // An item the player may keep can still be worn when its stage is removed: no equipment event tells us.
        ItemUseHandler.takeOffLocked(player);
    }

    /**
     * Whether a player may not have {@code stack} in a slot of another mod, where an item works just by being there.
     * On the client only {@code preventUse} is known.
     */
    public static boolean refusesWearing(Player player, ItemStack stack) {
        return LockResolver.isUseLocked(player, stack)
                || player instanceof ServerPlayer serverPlayer
                        && !LockResolver.isFree(player)
                        && LockResolver.isRestricted(serverPlayer, stack, Restriction.INVENTORY);
    }

    /** Before the first check after a login, a team may still be loading: that check then looks at these slots too. */
    public static void auditExtraSlotsOnChange(ServerPlayer player) {
        if (CarriedContainers.knows(player)) {
            auditExtraSlots(player);
        }
    }

    /** The same as for armour: a stack the player may hold goes to the inventory, any other one is thrown out. */
    public static void auditExtraSlots(ServerPlayer player) {
        if (StageManager.get().book().hasNoItemOrFluidLocks() || LockResolver.isFree(player)) {
            return;
        }
        for (IItemHandlerModifiable slots : extraSlots(player)) {
            for (int slot = 0; slot < slots.getSlots(); slot++) {
                ItemStack worn = slots.getStackInSlot(slot);
                if (worn.isEmpty() || !refusesWearing(player, worn)) {
                    continue;
                }
                ItemStack moved = worn.copy();
                slots.setStackInSlot(slot, ItemStack.EMPTY);
                if (!LockResolver.isRestricted(player, moved, Restriction.INVENTORY)) {
                    player.getInventory().add(moved);
                }
                if (!moved.isEmpty()) {
                    ItemStack left = dropLocked(player, moved);
                    if (slots.getStackInSlot(slot).isEmpty()) {
                        slots.setStackInSlot(slot, left);
                    } else {
                        returnLeftover(player, left);
                    }
                }
                LockMessages.use(player, worn);
            }
        }
    }

    /**
     * Throws a locked stack on the ground, marked so the pickup handler does not hand it back while it is locked. The
     * caller has already taken the stack from the player, and a mod can refuse the throw ({@code ItemTossEvent}): the
     * stack is then put on the ground without asking.
     *
     * @return what could not leave the player and must be put back, almost always empty
     */
    static ItemStack dropLocked(ServerPlayer player, ItemStack stack) {
        boolean waits = canThrowOut(player);
        if (!waits && ReturnedItems.get(player.level().getServer()).hold(player.getUUID(), stack)) {
            return ItemStack.EMPTY;
        }
        ItemStack kind = stack.copy();
        int before = countOf(player, kind);
        ItemEntity entity = player.drop(stack, false);
        if (entity == null) {
            // Some mods hand the stack back when they refuse the throw. Dropping it as well would duplicate it.
            int returned = countOf(player, kind) - before;
            int lost = Math.min(stack.getCount(), kind.getCount() - returned);
            if (lost <= 0) {
                return ItemStack.EMPTY;
            }
            ItemStack left = kind.copyWithCount(lost);
            entity = new ItemEntity(player.level(), player.getX(), player.getEyeY() - 0.3, player.getZ(), left);
            entity.setPickUpDelay(40);
            if (!player.level().addFreshEntity(entity)) {
                return left;
            }
        }
        entity.getPersistentData().putBoolean(DROPPED_BY_LOCK, true);
        if (waits) {
            keepForOwner(player, entity);
        }
        return ItemStack.EMPTY;
    }

    /** For what {@link #dropLocked} hands back when its place is taken by now. Nothing of it is ever lost. */
    static void returnLeftover(ServerPlayer player, ItemStack left) {
        // Takes what fits out of the stack.
        player.getInventory().add(left);
        if (!left.isEmpty()) {
            ReturnedItems.get(player.level().getServer()).keep(player.getUUID(), left);
        }
    }

    /**
     * Whether one more stack may wait for the player, here and in the whole world. The limits are for what gives a
     * locked item again and again.
     */
    static boolean canThrowOut(ServerPlayer player) {
        return WaitingStacks.get(player.level().getServer()).hasRoom(player.getUUID()) && player.level().getEntitiesOfClass(
                ItemEntity.class, player.getBoundingBox().inflate(16), InventoryAuditor::isKeptForOwner).size()
                < MAX_AROUND;
    }

    /**
     * The player did not choose to throw this, and may not be allowed to pick it up again for hours. So the stack
     * waits: no despawn, no fire or lava, no magnet, no mob, and nobody outside their team picks it up. All of it is
     * state that the game already checks, so a waiting stack costs nothing more than any other. The endless pickup
     * delay is for what collects items without asking {@link PickupHandler}, which lets the owner through. Hoppers do
     * not look at it: see {@code HopperBlockEntityMixin}. The void is for {@link ReturnedItems}.
     */
    private static void keepForOwner(ServerPlayer player, ItemEntity entity) {
        entity.getPersistentData().putBoolean(NO_MAGNET, true);
        entity.setUnlimitedLifetime();
        entity.setInvulnerable(true);
        entity.setNeverPickUp();
        entity.setTarget(player.getUUID());
        WaitingStacks.get(player.level().getServer()).add(player.getUUID(), entity);
    }

    static int countOf(ServerPlayer player, ItemStack kind) {
        Inventory inventory = player.getInventory();
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (ItemStack.isSameItemSameComponents(stack, kind)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    static boolean wasDroppedByLock(ItemEntity entity) {
        return entity.getPersistentData().getBooleanOr(DROPPED_BY_LOCK, false);
    }

    /** Whether the stack waits for one player. The target comes first: ordinary drops have none, nor any data. */
    public static boolean isKeptForOwner(ItemEntity entity) {
        return entity.getTarget() != null && wasDroppedByLock(entity);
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
        ItemStack locked = isForcedOut(fromBundle, owned) ? fromBundle : InventoryPlan.lockedStackMoved(
                containerInput,
                slot != null,
                // A slot that never gives its item (ghost or filter slot) only shows it.
                isForcedOut(inSlot, owned) && slot.mayPickup(player) ? inSlot : null,
                isForcedOut(carried, owned) ? carried : null,
                isForcedOut(inHotbar, owned) ? inHotbar : null);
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

    static boolean isForcedOut(ItemStack stack, Set<Identifier> owned) {
        return !stack.isEmpty() && LockResolver.isItemRestricted(stack, owned, Restriction.INVENTORY);
    }

    private static Identifier itemId(ItemStack stack) {
        return stack.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(stack.getItem());
    }
}
