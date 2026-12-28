package com.gabinx.chapters.compat.jei;

import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Hides and shows the ingredients of one kind in one JEI runtime. The kinds differ only by their {@link Stacks};
 * {@link JeiContents} has one for each.
 */
final class JeiContent<T> {
    /** What JEI's stacks of one kind are to Chapters. */
    interface Stacks<T> {
        IIngredientType<T> type();

        /** The id that locks use, or {@code null} for an empty stack. */
        @Nullable
        ResourceLocation idOf(T stack);

        /** A stack without any data, or {@code null} when nothing has this id. */
        @Nullable
        T plain(ResourceLocation id);

        /** Whether recipes that output {@code plain} are also found by looking for {@code listed}. */
        boolean standsFor(T listed, T plain);
    }

    private final IJeiRuntime jei;
    private final Stacks<T> stacks;
    /** Id → the stacks taken out of JEI, to put the same ones back. */
    private final Map<ResourceLocation, List<T>> removed = new HashMap<>();

    JeiContent(IJeiRuntime jei, Stacks<T> stacks) {
        this.jei = jei;
        this.stacks = stacks;
    }

    void hide(Set<ResourceLocation> ids) {
        if (ids.isEmpty()) {
            return;
        }
        IIngredientManager ingredients = jei.getIngredientManager();
        Map<ResourceLocation, List<T>> found = new LinkedHashMap<>();
        for (T stack : ingredients.getAllIngredients(stacks.type())) {
            ResourceLocation id = stacks.idOf(stack);
            if (id != null && ids.contains(id)) {
                found.computeIfAbsent(id, key -> new ArrayList<>()).add(stack);
            }
        }
        if (!found.isEmpty()) {
            // One call for all of them: JEI rebuilds its list at each call.
            ingredients.removeIngredientsAtRuntime(stacks.type(), found.values().stream().flatMap(List::stream).toList());
            found.forEach((id, taken) -> removed.put(id, List.copyOf(taken)));
        }
    }

    void show(Set<ResourceLocation> ids) {
        List<T> back = new ArrayList<>();
        for (ResourceLocation id : ids) {
            back.addAll(removedStacks(id));
            removed.remove(id);
        }
        if (!back.isEmpty()) {
            jei.getIngredientManager().addIngredientsAtRuntime(stacks.type(), back);
        }
    }

    /**
     * What to look recipes up with, once the id is hidden: the stacks JEI listed, so that each variant (potions,
     * enchanted books) is found, and the plain stack when none of them stands for it.
     */
    List<IFocus<?>> outputFoci(ResourceLocation id) {
        List<T> outputs = new ArrayList<>(removedStacks(id));
        T plain = stacks.plain(id);
        if (plain != null && outputs.stream().noneMatch(listed -> stacks.standsFor(listed, plain))) {
            outputs.add(plain);
        }
        List<IFocus<?>> foci = new ArrayList<>(outputs.size());
        for (T output : outputs) {
            foci.add(jei.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT, stacks.type(), output));
        }
        return foci;
    }

    private List<T> removedStacks(ResourceLocation id) {
        return removed.getOrDefault(id, List.of());
    }
}
