package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.compat.AcceptedItems;
import me.shedaniel.rei.api.client.gui.widgets.Slot;
import me.shedaniel.rei.api.client.gui.widgets.Tooltip;
import me.shedaniel.rei.api.client.gui.widgets.TooltipContext;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.view.ViewSearchBuilder;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** The slot of {@link SlotScript} in REI. */
final class ReiSlot implements SlotScript.Viewer {
    @Override
    public void open() {
        ViewSearchBuilder.builder().addRecipesFor(EntryStacks.of(SlotScript.OUTPUT)).open();
    }

    /** Its bounds are of a class of Cloth Config, which the tests are not compiled with. */
    @Override
    public int[] slot() {
        Slot slot = widget();
        var window = Minecraft.getInstance().getWindow();
        for (int y = 0; slot != null && y < window.getGuiScaledHeight(); y += 6) {
            for (int x = 0; x < window.getGuiScaledWidth(); x += 6) {
                if (slot.containsMouse(x, y)) {
                    return new int[] {x, y};
                }
            }
        }
        return null;
    }

    @Override
    public Item shown() {
        return ((ItemStack) widget().getCurrentEntry().getValue()).getItem();
    }

    @Override
    public boolean tooltipTells() {
        List<Tooltip.Entry> lines = widget().getCurrentTooltip(TooltipContext.ofMouse(Item.TooltipContext.of(Minecraft.getInstance().level))).entries();
        return lines.stream().anyMatch(line -> line.isText() && SlotScript.countsTwoOfFour(line.getAsText()))
                && lines.stream().anyMatch(line -> line.isTooltipComponent()
                        && line.getAsTooltipComponent() instanceof AcceptedItems grid && SlotScript.lockedLast(grid));
    }

    private static Slot widget() {
        if (Minecraft.getInstance().screen == null) {
            return null;
        }
        for (Slot slot : Widgets.<Slot>walk(Minecraft.getInstance().screen.children(), Slot.class::isInstance)) {
            if (slot.getEntries().size() == 4) {
                return slot;
            }
        }
        return null;
    }
}
