package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.compat.AcceptedItems;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.Widget;
import dev.emi.emi.screen.RecipeScreen;
import dev.emi.emi.screen.WidgetGroup;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;

import java.lang.reflect.Field;
import java.util.List;

/** The slot of {@link SlotScript} in EMI. */
final class EmiSlot implements SlotScript.Viewer {
    @Override
    public void open() {
        EmiApi.displayRecipes(EmiStack.of(SlotScript.OUTPUT));
    }

    @Override
    public int[] slot() {
        for (WidgetGroup group : groups()) {
            SlotWidget slot = in(group);
            if (slot != null) {
                Bounds bounds = slot.getBounds();
                return new int[] {group.x + bounds.x() + bounds.width() / 2, group.y + bounds.y() + bounds.height() / 2};
            }
        }
        return null;
    }

    /** What the mixin gave the slot to draw, by the clock of EMI. {@code null} when the tooltip describes another item. */
    @Override
    public Item shown() {
        SlotWidget slot = widget();
        long second;
        Item drawn;
        List<String> text;
        do {
            second = System.currentTimeMillis() / 1000;
            List<EmiStack> turning = ((EmiIngredient) read(SlotWidget.class, "chapters$shown", slot)).getEmiStacks();
            drawn = turning.get((int) (second % turning.size())).getItemStack().getItem();
            text = slot.getTooltip(0, 0).stream().filter(ClientTextTooltip.class::isInstance).map(EmiSlot::text).toList();
        } while (second != System.currentTimeMillis() / 1000);
        return text.contains(drawn.getDescription().getString()) ? drawn : null;
    }

    private static String text(ClientTooltipComponent line) {
        StringBuilder text = new StringBuilder();
        ((FormattedCharSequence) read(ClientTextTooltip.class, "text", line)).accept((index, style, letter) -> {
            text.appendCodePoint(letter);
            return true;
        });
        return text.toString();
    }

    private static Object read(Class<?> type, String name, Object owner) {
        try {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(owner);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public boolean tooltipTells() {
        return widget().getTooltip(0, 0).stream()
                .anyMatch(line -> line instanceof AcceptedItems grid && SlotScript.lockedLast(grid));
    }

    private static SlotWidget widget() {
        return groups().stream().map(EmiSlot::in).filter(slot -> slot != null).findFirst().orElseThrow();
    }

    private static SlotWidget in(WidgetGroup group) {
        for (Widget widget : group.widgets) {
            if (widget instanceof SlotWidget slot && slot.getStack().getEmiStacks().size() == 4) {
                return slot;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static List<WidgetGroup> groups() {
        if (!(Minecraft.getInstance().screen instanceof RecipeScreen screen)) {
            return List.of();
        }
        return (List<WidgetGroup>) read(RecipeScreen.class, "currentPage", screen);
    }
}
