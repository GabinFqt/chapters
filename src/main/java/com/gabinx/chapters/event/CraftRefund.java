package com.gabinx.chapters.event;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.stage.ServerState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Gives back the ingredients of a craft whose output {@link CraftingHandler#onCrafted} took away, all of it. The game
 * announces a craft before it takes the ingredients, so this looks at the grid again once that is done: before the next
 * click, or at the end of the tick.
 * <p>
 * One click can craft many times. The crafts are undone together, the last one first, and never while the click goes on:
 * a grid that is full again after each craft would let the click go on for ever.
 * <p>
 * Only a slot that lost exactly one item gets it back, so a grid that takes nothing, or another amount, never gains
 * anything. Nothing comes back either when the player has the output after all: the grid then announced a copy of it.
 * An ingredient that leaves something, like the bucket of milk, comes back in exchange for that: when it is neither in
 * the slot nor in the inventory, the ingredient is lost.
 * On the server thread. Without a craft to undo it costs one look at an empty list per tick.
 */
final class CraftRefund {
    private static final ServerState.Part<Deque<CraftRefund>> PENDING = ServerState.part(ArrayDeque::new);
    /** The menus that a line in the log was about: one says enough, and a click can craft 64 times. */
    private static final ServerState.Part<Set<Class<?>>> LOGGED = ServerState.part(HashSet::new);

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
        PENDING.get().addLast(new CraftRefund(player, output, grid, remainders));
    }

    /**
     * The craft is not undone: the ingredients would come on top of an output that the player may have, or get later.
     *
     * @param output a copy of what the craft made
     */
    static void notFound(ServerPlayer player, ItemStack output) {
        if (LOGGED.get().add(player.containerMenu.getClass())) {
            Chapters.LOGGER.warn("{} crafted {}, which is locked for them, in {}. Chapters did not find all of it to take it"
                    + " back, so the ingredients are not given back either. This is said once for each kind of menu",
                    player.getGameProfile().getName(), output, player.containerMenu.getClass().getName());
        }
    }

    static void settle() {
        Deque<CraftRefund> pending = PENDING.get();
        CraftRefund refund;
        while ((refund = pending.pollLast()) != null) {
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
            notFound(player, output);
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
