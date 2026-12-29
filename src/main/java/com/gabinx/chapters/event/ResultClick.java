package com.gabinx.chapters.event;

import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.atomic.AtomicReference;

/**
 * A click that takes something out of a slot, while the game carries it out, with what the player already had of that
 * item. A grid can add its output to stacks that the player owns and announce the craft after that, with a copy, as the
 * game does for a shift-click. Then only the difference tells what was crafted: see {@link CraftingHandler#onCrafted}.
 * One click at a time, on the server thread.
 */
public final class ResultClick {
    private static final ServerState.Part<AtomicReference<ResultClick>> CURRENT = ServerState.part(AtomicReference::new);

    private final ServerPlayer player;
    private final Slot slot;
    private final ItemStack kind;
    /** How many of the kind each slot of the inventory had. */
    private final int[] before;
    private final int carriedBefore;

    private ResultClick(ServerPlayer player, Slot slot) {
        this.player = player;
        this.slot = slot;
        kind = slot.getItem().copy();
        Inventory inventory = player.getInventory();
        before = new int[inventory.getContainerSize()];
        for (int i = 0; i < before.length; i++) {
            before[i] = countIn(inventory.getItem(i));
        }
        carriedBefore = countIn(player.containerMenu.getCarried());
    }

    /**
     * Before the game carries out a click that was not refused.
     *
     * @return whether {@link #end} has to follow, also when the click throws
     */
    public static boolean begin(AbstractContainerMenu menu, int slotId, Player clicker) {
        if (slotId < 0
                || slotId >= menu.slots.size()
                || !(clicker instanceof ServerPlayer player)
                || StageManager.get().book().hasNoCraftLocks()
                || player.containerMenu != menu) {
            return false;
        }
        Slot slot = menu.getSlot(slotId);
        if (slot.container == player.getInventory() || !slot.hasItem() || LockResolver.isFree(player)) {
            return false;
        }
        CURRENT.get().set(new ResultClick(player, slot));
        return true;
    }

    public static void end() {
        CURRENT.get().set(null);
    }

    /** The click that crafts this for the player, or {@code null} when they did not craft it with a click in a slot. */
    @Nullable
    static ResultClick of(ServerPlayer player, ItemStack crafted) {
        ResultClick click = CURRENT.get().get();
        return click != null && click.player == player && ItemStack.isSameItemSameComponents(click.kind, crafted) ? click : null;
    }

    /**
     * Takes away what the player has more than before the click, and no more than one craft makes. What did not fit in the
     * inventory still lies in the slot, for the game to drop it.
     *
     * @return how many were taken
     */
    int takeMerged(int crafted) {
        ItemStack carried = player.containerMenu.getCarried();
        int left = crafted - take(carried, carriedBefore, crafted);
        if (carried.isEmpty()) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
        }
        Inventory inventory = player.getInventory();
        for (int i = 0; i < before.length && left > 0; i++) {
            int taken = take(inventory.getItem(i), before[i], left);
            if (taken > 0) {
                inventory.setChanged();
                left -= taken;
            }
        }
        ItemStack rest = slot.getItem();
        if (left > 0 && left < crafted && countIn(rest) == left) {
            rest.setCount(0);
            left = 0;
        }
        return crafted - left;
    }

    private int take(ItemStack stack, int had, int atMost) {
        int more = Math.clamp(countIn(stack) - had, 0, atMost);
        stack.shrink(more);
        return more;
    }

    private int countIn(ItemStack stack) {
        return ItemStack.isSameItemSameComponents(stack, kind) ? stack.getCount() : 0;
    }
}
