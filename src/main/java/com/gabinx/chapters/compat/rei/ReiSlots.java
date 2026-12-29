package com.gabinx.chapters.compat.rei;

import com.gabinx.chapters.compat.AcceptedItems;
import com.gabinx.chapters.compat.RecipeSlots;
import me.shedaniel.rei.api.client.gui.widgets.Slot;
import me.shedaniel.rei.api.client.gui.widgets.Tooltip;
import me.shedaniel.rei.api.common.entry.EntryStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The recipe slots of REI, for the mixin on them. */
public final class ReiSlots {
    /** The grid of REI, by name: it is not in its API. */
    private static final String GRID = "TooltipProcessor";

    private ReiSlots() {
    }

    /** @param current where the slot is on its way through everything it accepts */
    public static EntryStack<?> shown(Slot slot, EntryStack<?> current) {
        List<EntryStack<?>> accepted = slot.getEntries();
        if (accepted.size() < 2) {
            return current;
        }
        List<EntryStack<?>> shown = RecipeSlots.shown(accepted, ReiSlots::item);
        return shown == accepted ? current : shown.get(Math.max(0, accepted.indexOf(current)) % shown.size());
    }

    /** Adds how many are unlocked, and draws the grid of REI again with the locked items last and dark. */
    @Nullable
    public static Tooltip tooltip(Slot slot, @Nullable Tooltip tooltip) {
        List<EntryStack<?>> accepted = slot.getEntries();
        Component count = tooltip == null ? null : RecipeSlots.count(accepted, ReiSlots::item);
        if (count == null) {
            return tooltip;
        }
        List<Tooltip.Entry> lines = tooltip.entries();
        int grid = 0;
        while (grid < lines.size() && !isGrid(lines.get(grid))) {
            grid++;
        }
        if (grid < lines.size() && accepted.stream().noneMatch(entry -> item(entry) == null)) {
            lines.set(grid, Tooltip.entry(new AcceptedItems(
                    RecipeSlots.sorted(accepted, ReiSlots::item).stream().map(ReiSlots::item).toList())));
        }
        lines.add(grid, Tooltip.entry(count));
        return tooltip;
    }

    private static boolean isGrid(Tooltip.Entry line) {
        return line.isTooltipComponent() && line.getAsTooltipComponent().getClass().getSimpleName().equals(GRID);
    }

    @Nullable
    private static ItemStack item(@Nullable EntryStack<?> entry) {
        return entry != null && entry.getValue() instanceof ItemStack stack ? stack : null;
    }
}
