package com.gabinx.chapters.e2e.client;

import dev.architectury.fluid.FluidStack;
import me.shedaniel.rei.api.client.REIRuntime;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.registry.entry.EntryRegistry;
import me.shedaniel.rei.api.client.view.ViewSearchBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.level.material.Fluid;

import java.util.function.Predicate;

/** Reads what REI draws from: the entry list, the page of it on the screen, and the search behind its recipe screen. */
final class ReiProbes {
    private static final CategoryIdentifier<?> CRAFTING = CategoryIdentifier.of("minecraft", "plugins/crafting");

    private ReiProbes() {
    }

    /** The server sends the recipes some seconds after REI has loaded. Before that, a locked recipe is missing by itself. */
    static boolean ready() {
        return ModInternals.reiSettled() && !DisplayRegistry.getInstance().get(CRAFTING).isEmpty();
    }

    /** A different object after each REI load. The list starts with content that no test locks. */
    static Object loadMarker() {
        return EntryRegistry.getInstance().getEntryStacks().findFirst().orElse(null);
    }

    static boolean itemVisible(Item item) {
        return visible(value -> value instanceof ItemStack stack && stack.is(item));
    }

    static boolean potionVisible(Holder<Potion> potion) {
        return visible(value -> value instanceof ItemStack stack && stack.is(Items.POTION)
                && stack.get(DataComponents.POTION_CONTENTS) != null
                && stack.get(DataComponents.POTION_CONTENTS).is(potion));
    }

    static boolean fluidVisible(Fluid fluid) {
        return visible(value -> value instanceof FluidStack stack && stack.getFluid() == fluid);
    }

    /** Where the item is in the list, to see that it comes back to its place. */
    static int position(Item item) {
        int position = 0;
        for (EntryStack<?> entry : EntryRegistry.getInstance().getPreFilteredList()) {
            if (entry.getValue() instanceof ItemStack stack && stack.is(item)) {
                return position;
            }
            position++;
        }
        return -1;
    }

    private static boolean visible(Predicate<Object> value) {
        return EntryRegistry.getInstance().getPreFilteredList().stream().anyMatch(entry -> value.test(entry.getValue()));
    }

    /** Types in REI's search bar, which exists once a screen with an inventory was open. */
    static void search(String text) {
        REIRuntime.getInstance().getSearchTextField().setText(text);
    }

    /** On the page of the search result that is on the screen. */
    static boolean onScreen(Item item) {
        return REIRuntime.getInstance().getOverlay()
                .map(overlay -> overlay.getEntryList().getEntries()
                        .anyMatch(entry -> entry.getValue() instanceof ItemStack stack && stack.is(item)))
                .orElse(false);
    }

    /** On the "recipes" page of the output. */
    static boolean recipeVisible(Identifier recipeId, Item output) {
        return contains(ViewSearchBuilder.builder().addRecipesFor(EntryStacks.of(output)), recipeId);
    }

    /** On the "uses" page of the crafting table, which lists every crafting recipe. */
    static boolean onCraftingTablePage(Identifier recipeId) {
        return contains(ViewSearchBuilder.builder().addUsagesFor(EntryStacks.of(Items.CRAFTING_TABLE)), recipeId);
    }

    private static boolean contains(ViewSearchBuilder search, Identifier recipeId) {
        return search.mergingDisplays(false).streamDisplays()
                .anyMatch(display -> display.provideInternalDisplayIds().contains(recipeId));
    }
}
