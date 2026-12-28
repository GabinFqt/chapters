package com.gabinx.chapters.compat.emi;

import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.recipe.EmiRecipeManager;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * EMI's recipe manager with the locked recipes left out of every list. It asks {@code hidden} at each call,
 * so a stage change needs no work here.
 */
record FilteredRecipeManager(EmiRecipeManager full, Supplier<HiddenEmiContent> hidden) implements EmiRecipeManager {
    @Override
    public List<EmiRecipeCategory> getCategories() {
        return full.getCategories();
    }

    @Override
    public List<EmiIngredient> getWorkstations(EmiRecipeCategory category) {
        return hidden.get().visibleIngredients(full.getWorkstations(category));
    }

    @Override
    public List<EmiRecipe> getRecipes() {
        return hidden.get().visibleRecipes(full.getRecipes());
    }

    @Override
    public List<EmiRecipe> getRecipes(EmiRecipeCategory category) {
        return hidden.get().visibleRecipes(full.getRecipes(category));
    }

    /**
     * Not filtered. EMI looks recipes up by id to read the player's saved favorites and recipe tree, and it saves
     * them again without the ones it did not find: a lock would delete them for good.
     */
    @Override
    @Nullable
    public EmiRecipe getRecipe(ResourceLocation id) {
        return full.getRecipe(id);
    }

    @Override
    public List<EmiRecipe> getRecipesByInput(EmiStack stack) {
        return hidden.get().visibleRecipes(full.getRecipesByInput(stack));
    }

    @Override
    public List<EmiRecipe> getRecipesByOutput(EmiStack stack) {
        return hidden.get().visibleRecipes(full.getRecipesByOutput(stack));
    }
}
