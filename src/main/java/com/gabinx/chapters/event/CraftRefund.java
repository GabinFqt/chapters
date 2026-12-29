package com.gabinx.chapters.event;

import com.gabinx.chapters.stage.ServerState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Gives back the ingredients of a craft whose output {@link CraftingHandler#onCrafted} took away. The game announces a
 * craft before it takes the ingredients, so this looks at the grid again once that is done: at the next craft, before
 * the next click, or at the end of the tick.
 * <p>
 * Only a slot that lost exactly one item gets it back, so a grid that takes nothing, or another amount, never gains
 * anything. Nothing comes back either when the player has the output after all: the grid then announced a copy of it.
 * An ingredient that leaves something, like the bucket of milk, comes back in exchange for that: when it is neither in
 * the slot nor in the inventory, the ingredient is lost.
 * One craft at a time, on the server thread. Without one it costs a null check per tick.
 */
final class CraftRefund {
    private static final ServerState.Part<AtomicReference<CraftRefund>> PENDING = ServerState.part(AtomicReference::new);

    private final ServerPlayer player;
    private final ItemStack output;
    private final int outputBefore;
    private final Container grid;
    private final List<ItemStack> before;
    /** What the craft leaves of each ingredient. */
    private final List<ItemStack> remainders;
    /** How much of it the player had. */
    private final int[] remaindersBefore;

    private CraftRefund(ServerPlayer player, ItemStack output, Container grid, List<ItemStack> remainders) {
        this.player = player;
        this.output = output;
        this.outputBefore = outputOwned();
        this.grid = grid;
        before = new ArrayList<>(grid.getContainerSize());
        for (int slot = 0; slot < grid.getContainerSize(); slot++) {
            before.add(grid.getItem(slot).copy());
        }
        this.remainders = remainders;
        remaindersBefore = remainders.stream()
                .mapToInt(left -> left.isEmpty() ? 0 : LockedDrops.countOf(player, left)).toArray();
    }

    /**
     * Call it while the grid still holds the ingredients, once the output is taken away.
     *
     * @param output     a copy of what the craft made
     * @param remainders what it leaves in each slot of the grid, mostly nothing
     */
    static void expect(ServerPlayer player, ItemStack output, Container grid, List<ItemStack> remainders) {
        settle();
        PENDING.get().set(new CraftRefund(player, output, grid, remainders));
    }

    static void settle() {
        AtomicReference<CraftRefund> pending = PENDING.get();
        CraftRefund refund = pending.get();
        if (refund != null) {
            pending.set(null);
            refund.giveBack();
        }
    }

    private int outputOwned() {
        ItemStack carried = player.containerMenu.getCarried();
        return LockedDrops.countOf(player, output)
                + (ItemStack.isSameItemSameComponents(carried, output) ? carried.getCount() : 0);
    }

    private void giveBack() {
        if (outputOwned() > outputBefore) {
            return;
        }
        for (int slot = 0; slot < before.size() && slot < grid.getContainerSize(); slot++) {
            ItemStack had = before.get(slot);
            ItemStack now = grid.getItem(slot);
            if (had.isEmpty()) {
                continue;
            }
            ItemStack remainder = remainders.get(slot);
            boolean leftInSlot = !remainder.isEmpty() && had.getCount() == 1 && ItemStack.matches(now, remainder);
            boolean sameItem = now.isEmpty() || ItemStack.isSameItemSameComponents(now, had);
            boolean lostOne = sameItem && now.getCount() == had.getCount() - 1;
            if (leftInSlot || lostOne && (remainder.isEmpty() || takeBack(remainder, remaindersBefore[slot]))) {
                grid.setItem(slot, had);
            }
        }
    }

    /** Takes what the craft has put in the inventory. It was not there before, so nobody loses anything of their own. */
    private boolean takeBack(ItemStack remainder, int ownedBefore) {
        if (LockedDrops.countOf(player, remainder) - ownedBefore < remainder.getCount()) {
            return false;
        }
        Inventory inventory = player.getInventory();
        int missing = remainder.getCount();
        for (int slot = inventory.getContainerSize() - 1; slot >= 0 && missing > 0; slot--) {
            if (ItemStack.isSameItemSameComponents(inventory.getItem(slot), remainder)) {
                missing -= inventory.removeItem(slot, missing).getCount();
            }
        }
        return true;
    }
}
