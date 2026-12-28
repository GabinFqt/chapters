package com.gabinx.chapters.event;

import com.gabinx.chapters.stage.ServerState;
import net.minecraft.world.Container;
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
 * anything. One craft at a time, on the server thread. Without one it costs a null check per tick.
 */
final class CraftRefund {
    private static final ServerState.Part<AtomicReference<CraftRefund>> PENDING = ServerState.part(AtomicReference::new);

    private final Container grid;
    private final List<ItemStack> before;

    private CraftRefund(Container grid) {
        this.grid = grid;
        before = new ArrayList<>(grid.getContainerSize());
        for (int slot = 0; slot < grid.getContainerSize(); slot++) {
            before.add(grid.getItem(slot).copy());
        }
    }

    /** Call it while the grid still holds the ingredients. */
    static void expect(Container grid) {
        settle();
        PENDING.get().set(new CraftRefund(grid));
    }

    static void settle() {
        AtomicReference<CraftRefund> pending = PENDING.get();
        CraftRefund refund = pending.get();
        if (refund != null) {
            pending.set(null);
            refund.giveBack();
        }
    }

    private void giveBack() {
        for (int slot = 0; slot < before.size() && slot < grid.getContainerSize(); slot++) {
            ItemStack had = before.get(slot);
            ItemStack now = grid.getItem(slot);
            boolean sameItem = now.isEmpty() || ItemStack.isSameItemSameComponents(now, had);
            if (!had.isEmpty() && sameItem && now.getCount() == had.getCount() - 1) {
                grid.setItem(slot, had);
            }
        }
    }
}
