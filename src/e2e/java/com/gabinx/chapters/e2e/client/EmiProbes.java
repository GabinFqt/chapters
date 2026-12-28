package com.gabinx.chapters.e2e.client;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.config.EmiConfig;
import dev.emi.emi.registry.EmiRecipes;
import dev.emi.emi.registry.EmiStackList;
import dev.emi.emi.runtime.EmiReloadManager;
import dev.emi.emi.search.EmiSearch;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;

import java.util.List;

/** Reads what EMI draws from: the item list, the search result, and the recipe lists of its recipe screen. */
public final class EmiProbes {
    private EmiProbes() {
    }

    public static boolean ready() {
        // The thread that sorts the recipes replaces the recipe manager once more after the load.
        return EmiReloadManager.isLoaded() && EmiRecipes.activeWorker == null;
    }

    /** A different object after each EMI load. */
    public static Object loadMarker() {
        return EmiSearch.bakedStacks;
    }

    public static boolean itemVisible(Item item) {
        return listed(EmiStackList.filteredStacks, item);
    }

    public static boolean fluidVisible(Fluid fluid) {
        return listed(EmiStackList.filteredStacks, fluid);
    }

    /** True when the item is in the search result, which is the list the player scrolls. */
    public static boolean itemListed(Item item) {
        return listed(EmiSearch.stacks, item);
    }

    /** Types in EMI's search bar. */
    public static void search(String text) {
        // On by default in a dev environment. It adds warnings that a player never sees.
        EmiConfig.devMode = false;
        EmiApi.setSearchText(text);
    }

    private static boolean listed(List<? extends EmiIngredient> stacks, Object key) {
        for (EmiIngredient ingredient : stacks) {
            for (EmiStack stack : ingredient.getEmiStacks()) {
                if (key.equals(stack.getKey())) {
                    return true;
                }
            }
        }
        return false;
    }

    /** On the "recipes" page of the output. */
    public static boolean recipeVisible(ResourceLocation recipeId, Item output) {
        return contains(EmiApi.getRecipeManager().getRecipesByOutput(EmiStack.of(output)), recipeId);
    }

    /** On the "uses" page of the crafting table, which EMI fills from another map. */
    public static boolean onCraftingTablePage(ResourceLocation recipeId) {
        return contains(EmiRecipes.byWorkstation.getOrDefault(EmiStack.of(Items.CRAFTING_TABLE), List.of()), recipeId);
    }

    private static boolean contains(List<EmiRecipe> recipes, ResourceLocation recipeId) {
        return recipes.stream().anyMatch(recipe -> recipeId.equals(recipe.getId()));
    }
}
