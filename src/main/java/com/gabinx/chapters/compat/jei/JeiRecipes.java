package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.RecipeHideLedger;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Hides and shows recipes in one JEI runtime. Finding a recipe only puts it on record; {@link #hideFound} tells JEI,
 * once for all that was found.
 */
final class JeiRecipes {
    private final IJeiRuntime jei;
    private final IRecipeManager manager;
    /** Every recipe Chapters hides, and why. Nothing else may be shown again. */
    private final RecipeHideLedger<Lock, HiddenRecipe> ledger = new RecipeHideLedger<>();
    private final Map<IRecipeType<?>, Set<Object>> found = new LinkedHashMap<>();

    JeiRecipes(IJeiRuntime jei) {
        this.jei = jei;
        this.manager = jei.getRecipeManager();
    }

    /**
     * Finds every recipe that shows the content of {@code lock} in an output slot, whatever its category. The cost is
     * one category lookup, plus the categories that really produce it.
     */
    void findOutputs(Lock lock, List<IFocus<?>> outputs) {
        if (outputs.isEmpty()) {
            return;
        }
        for (IRecipeCategory<?> category
                : manager.createRecipeCategoryLookup().limitFocus(outputs).includeHidden().get().toList()) {
            IRecipeType<?> type = category.getRecipeType();
            hold(
                    type,
                    manager.createRecipeLookup(type).limitFocus(outputs).includeHidden().get().toList(),
                    () -> manager.createRecipeLookup(type).limitFocus(outputs).get(),
                    recipe -> lock);
        }
    }

    /** Finds the recipes with these ids. The cost is one pass over all recipes, however many ids there are. */
    void findIds(Set<Identifier> ids) {
        if (ids.isEmpty()) {
            return;
        }
        for (IRecipeType<?> type : jei.getJeiHelpers().getAllRecipeTypes().toList()) {
            hold(
                    type,
                    manager.createRecipeLookup(type).includeHidden().get()
                            .filter(recipe -> recipe instanceof RecipeHolder<?> holder && ids.contains(holder.id().identifier()))
                            .toList(),
                    () -> manager.createRecipeLookup(type).get(),
                    recipe -> new Lock(ContentKind.RECIPE, ((RecipeHolder<?>) recipe).id().identifier()));
        }
    }

    @SuppressWarnings("unchecked")
    void hideFound() {
        found.forEach((type, recipes) -> change(manager::hideRecipes, type, recipes));
        found.clear();
    }

    /** Shows the recipes that no other lock holds. */
    @SuppressWarnings("unchecked")
    void release(Collection<Lock> locks) {
        Map<IRecipeType<?>, Set<Object>> free = new LinkedHashMap<>();
        for (HiddenRecipe hidden : ledger.release(locks)) {
            free.computeIfAbsent(hidden.type, key -> identitySet()).add(hidden.recipe);
        }
        free.forEach((type, recipes) -> change(manager::unhideRecipes, type, recipes));
    }

    /**
     * Records {@code recipes} in the ledger and notes those that must be hidden now. {@code recipes} includes hidden
     * ones, because one that Chapters already hides needs this lock on record too. One that is hidden and not in the
     * ledger was hidden by somebody else (KubeJS, another plugin): it is left alone, now and on unlock.
     * JEI also leaves out by itself the entries of a linked recipe (such as armor trims) whose ingredient is gone.
     */
    private void hold(
            IRecipeType<?> type,
            List<?> recipes,
            Supplier<? extends Stream<?>> visibleRecipes,
            Function<Object, Lock> lockOf
    ) {
        Set<Object> visible = null;
        for (Object recipe : recipes) {
            HiddenRecipe hidden = new HiddenRecipe(type, recipe);
            if (!ledger.holds(hidden)) {
                if (visible == null) {
                    visible = identitySet();
                    visibleRecipes.get().forEach(visible::add);
                }
                if (!visible.contains(recipe)) {
                    continue;
                }
            }
            if (ledger.hold(lockOf.apply(recipe), hidden)) {
                found.computeIfAbsent(type, key -> identitySet()).add(recipe);
            }
        }
    }

    /** JEI tracks hidden recipes by identity, and its unhide tests every hidden recipe against the given collection. */
    private static Set<Object> identitySet() {
        return Collections.newSetFromMap(new IdentityHashMap<>());
    }

    /** The recipes were read from {@code type}, so the unchecked casts hold. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void change(BiConsumer<IRecipeType, Collection> call, IRecipeType<?> type, Collection<?> recipes) {
        call.accept(type, recipes);
    }

    /** A recipe of one category, compared by identity like JEI does: two recipes may share an id. */
    private record HiddenRecipe(IRecipeType<?> type, Object recipe) {
        HiddenRecipe {
            Objects.requireNonNull(type);
            Objects.requireNonNull(recipe);
        }

        @Override
        public boolean equals(Object obj) {
            return obj instanceof HiddenRecipe other && recipe == other.recipe && type.equals(other.type);
        }

        @Override
        public int hashCode() {
            return 31 * type.hashCode() + System.identityHashCode(recipe);
        }
    }
}
