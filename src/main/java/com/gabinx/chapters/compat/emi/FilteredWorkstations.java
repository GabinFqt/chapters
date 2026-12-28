package com.gabinx.chapters.compat.emi;

import com.google.common.collect.ForwardingMap;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.stack.EmiStack;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * EMI's workstation → recipes map, which the "uses" page of a crafting table reads without the recipe manager.
 * Reads leave the locked recipes out. EMI fills and clears the map through this object, so those calls go
 * straight to the real map.
 */
final class FilteredWorkstations extends ForwardingMap<EmiStack, List<EmiRecipe>> {
    private final Map<EmiStack, List<EmiRecipe>> full;
    private final Supplier<HiddenEmiContent> hidden;

    FilteredWorkstations(Map<EmiStack, List<EmiRecipe>> full, Supplier<HiddenEmiContent> hidden) {
        this.full = full;
        this.hidden = hidden;
    }

    @Override
    protected Map<EmiStack, List<EmiRecipe>> delegate() {
        return full;
    }

    @Override
    public List<EmiRecipe> get(Object workstation) {
        return getOrDefault(workstation, null);
    }

    @Override
    public List<EmiRecipe> getOrDefault(Object workstation, List<EmiRecipe> fallback) {
        List<EmiRecipe> recipes = full.get(workstation);
        return recipes == null ? fallback : hidden.get().visibleRecipes(recipes);
    }

    /** EMI adds to the list this returns, so it must be the real one. */
    @Override
    public List<EmiRecipe> computeIfAbsent(EmiStack workstation, Function<? super EmiStack, ? extends List<EmiRecipe>> make) {
        return full.computeIfAbsent(workstation, make);
    }
}
