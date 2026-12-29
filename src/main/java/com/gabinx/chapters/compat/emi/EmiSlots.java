package com.gabinx.chapters.compat.emi;

import com.gabinx.chapters.compat.AcceptedItems;
import com.gabinx.chapters.compat.RecipeSlots;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** The recipe slots of EMI, for the mixin on them. Only what is drawn changes: a click still means the whole slot. */
public final class EmiSlots {
    /** The grids of EMI, by name: they are not in its API. The first one has the tooltip of one item under it. */
    private static final String LIST_GRID = "IngredientTooltipComponent";
    private static final Set<String> GRIDS = Set.of(LIST_GRID, "TagTooltipComponent");

    private EmiSlots() {
    }

    public static EmiIngredient shown(EmiIngredient slot) {
        List<EmiStack> accepted = slot.getEmiStacks();
        List<EmiStack> shown = RecipeSlots.shown(accepted, EmiStack::getItemStack);
        if (shown == accepted) {
            return slot;
        }
        EmiIngredient drawn = shown.size() == 1 ? shown.getFirst().copy() : EmiIngredient.of(shown);
        return drawn.setAmount(slot.getAmount()).setChance(slot.getChance());
    }

    /**
     * Adds how many are unlocked, and draws the grid of EMI again with the locked items last and dark. Under it, EMI
     * describes one of everything the slot accepts: it has to be the one that is drawn.
     *
     * @param lines the tooltip of the ingredient alone, without what the slot adds to it
     */
    public static List<ClientTooltipComponent> tooltip(EmiIngredient slot, List<ClientTooltipComponent> lines) {
        List<EmiStack> accepted = slot.getEmiStacks();
        Component count = RecipeSlots.count(accepted, EmiStack::getItemStack);
        if (count == null) {
            return lines;
        }
        List<ClientTooltipComponent> changed = new ArrayList<>(lines);
        int grid = 0;
        while (grid < changed.size() && !GRIDS.contains(changed.get(grid).getClass().getSimpleName())) {
            grid++;
        }
        if (grid < changed.size() && changed.get(grid).getClass().getSimpleName().equals(LIST_GRID)) {
            changed.subList(grid + 1, changed.size()).clear();
            changed.addAll(current(shown(slot).getEmiStacks()).copy().setAmount(slot.getAmount()).getTooltip());
        }
        if (grid < changed.size() && accepted.stream().noneMatch(stack -> stack.getItemStack().isEmpty())) {
            changed.set(grid, new AcceptedItems(
                    RecipeSlots.sorted(accepted, EmiStack::getItemStack).stream().map(EmiStack::getItemStack).toList()));
        }
        changed.add(grid, ClientTooltipComponent.create(count.getVisualOrderText()));
        return changed;
    }

    /** The one that EMI draws now: it goes by the clock, a second each. */
    private static EmiStack current(List<EmiStack> turning) {
        return turning.get((int) (System.currentTimeMillis() / 1000 % turning.size()));
    }
}
