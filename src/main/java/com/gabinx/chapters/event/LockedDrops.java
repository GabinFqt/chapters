package com.gabinx.chapters.event;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.LockResolver;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.function.Consumer;

/** What happens to a stack that a lock takes from a player: where it goes, who can pick it up, and when there are too many. */
public final class LockedDrops {
    /** Mark in the entity data of a stack this class has dropped. */
    private static final String DROPPED_BY_LOCK = "chapters:dropped_by_lock";

    /** Many mods read this mark of an item on the ground: their magnets leave it there. */
    private static final String NO_MAGNET = "PreventRemoteMovement";

    /**
     * Around one place, whoever they wait for. With {@link WaitingStacks#MAX_FOR_PLAYER} it says when stacks go to
     * {@link ReturnedItems} instead.
     */
    private static final int MAX_AROUND = 128;

    private LockedDrops() {
    }

    /**
     * Throws a locked stack on the ground, marked so the pickup handler does not hand it back while it is locked. The
     * caller has already taken the stack from the player. What another mod does not let onto the ground is kept for them.
     *
     * @return what could not leave the player and must be put back, almost always empty
     */
    static ItemStack drop(ServerPlayer player, ItemStack stack) {
        boolean waits = canThrowOut(player);
        ReturnedItems returned = ReturnedItems.get(player.level().getServer());
        if (!waits && returned.hold(player.getUUID(), stack)) {
            return ItemStack.EMPTY;
        }
        ItemStack left = putOnGround(player, stack, entity -> {
            entity.getPersistentData().putBoolean(DROPPED_BY_LOCK, true);
            if (waits) {
                keepForOwner(player, entity);
            }
        });
        return left.isEmpty() || returned.hold(player.getUUID(), left) ? ItemStack.EMPTY : left;
    }

    /**
     * Throws a stack like the player does, without {@code ItemTossEvent}. A mod that cancels that event may have taken the
     * stack or not, and nothing tells which: the stack would be there twice, or nowhere.
     *
     * @param onGround gets the entity once it is in the world
     * @return what is left when a mod keeps the entity out of the world: without what it took, or gave back to the player
     */
    static ItemStack putOnGround(ServerPlayer player, ItemStack stack, Consumer<ItemEntity> onGround) {
        ItemStack kind = stack.copy();
        // The game would add the entity itself, and not say whether that worked.
        Collection<ItemEntity> captured = player.captureDrops(new ArrayList<>());
        ItemEntity entity = player.drop(stack, false, false);
        player.captureDrops(captured);
        if (entity == null) {
            return stack;
        }
        int before = countOf(player, kind);
        if (player.level().addFreshEntity(entity)) {
            onGround.accept(entity);
            return ItemStack.EMPTY;
        }
        int returned = Math.max(0, countOf(player, kind) - before);
        ItemStack left = kind.copyWithCount(Math.max(0, Math.min(entity.getItem().getCount(), kind.getCount() - returned)));
        Chapters.LOGGER.warn("Another mod kept {} out of the world, which a lock took from {} or gives back to them. {} are back"
                + " in their inventory, and Chapters keeps {}", kind, player.getGameProfile().getName(), returned, left.getCount());
        return left;
    }

    /**
     * Empties a slot that holds a stack the player may not have there. A stack that they may still carry goes to their
     * inventory, and what does not fit, or any other stack, is thrown out.
     *
     * @return whether all of it has left the slot, which is nearly always so
     */
    static boolean takeOut(ServerPlayer player, SlotAccess slot) {
        // Others may still read the stack that was there, so move a copy and leave that object whole.
        ItemStack moved = slot.get().copy();
        slot.set(ItemStack.EMPTY);
        if (!LockResolver.isRestricted(player, moved, Restriction.INVENTORY)) {
            // Takes what fits out of the stack.
            player.getInventory().add(moved);
        }
        ItemStack left = moved.isEmpty() ? moved : drop(player, moved);
        if (left.isEmpty()) {
            return true;
        }
        if (slot.get().isEmpty()) {
            slot.set(left);
        } else {
            // Whoever refused the throw has already put a part of the stack back into this slot.
            returnLeftover(player, left);
        }
        return false;
    }

    /** For what {@link #drop} hands back when its place is taken by now. Nothing of it is ever lost. */
    static void returnLeftover(ServerPlayer player, ItemStack left) {
        // Takes what fits out of the stack.
        player.getInventory().add(left);
        if (!left.isEmpty()) {
            ReturnedItems.get(player.level().getServer()).keep(player.getUUID(), left);
        }
    }

    /** Whether {@link #drop} keeps the stack for its owner. When not, it would become a drop like any other. */
    static boolean hasPlaceFor(ServerPlayer player, ItemStack stack) {
        return canThrowOut(player) || ReturnedItems.get(player.level().getServer()).hasRoom(player.getUUID(), stack);
    }

    /**
     * Whether one more stack may wait for the player, here and in the whole world. The limits are for what gives a
     * locked item again and again.
     */
    private static boolean canThrowOut(ServerPlayer player) {
        return WaitingStacks.hasRoom(player) && player.level().getEntitiesOfClass(
                ItemEntity.class, player.getBoundingBox().inflate(16), LockedDrops::isKeptForOwner).size()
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
        WaitingStacks.get(player.level().getServer()).add(player.getUUID(), entity.getUUID(), player.level().getGameTime());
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
        //? if <26 {
        return entity.getPersistentData().getBoolean(DROPPED_BY_LOCK);
        //?} else {
        /*return entity.getPersistentData().getBooleanOr(DROPPED_BY_LOCK, false);
        *///?}
    }

    /** Whether the stack waits for one player. The target comes first: ordinary drops have none, nor any data. */
    public static boolean isKeptForOwner(ItemEntity entity) {
        return entity.getTarget() != null && wasDroppedByLock(entity);
    }
}
