package com.gabinx.chapters.stage;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.wrapper.RecipeWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * The game stops at the first recipe that fits. When that one is locked, another one can fit the same items: this looks
 * for the first that the machine may craft.
 * <p>
 * Only a refused machine comes here, but it does on every tick, and the search goes through all recipes of the type. So
 * what is kept is which other recipes fit, mostly none, and not what one machine may do: that is asked again each time,
 * with a few lookups. A login, a stage or a new machine then makes nobody search. Only other items do, or another amount
 * of them, and a reload of the recipes. Machines with the same items share one search.
 */
final class NextRecipe {
    private static final int MAX_SHARED = 4096;
    private static final int MAX_FOR_MACHINE = 64;

    /** What holds nothing but items, by its exact class. Any other input can have a fluid in it, for one. */
    //? if <26 {
    private static final Set<Class<?>> ONLY_ITEMS =
            Set.of(SingleRecipeInput.class, CraftingInput.class, SmithingRecipeInput.class, RecipeWrapper.class);
    //?} else {
    /*@SuppressWarnings("removal")
    private static final Set<Class<?>> ONLY_ITEMS =
            Set.of(SingleRecipeInput.class, CraftingInput.class, SmithingRecipeInput.class, RecipeWrapper.class);
    *///?}

    /** By level, or by machine for an input that says more than its items. Server thread only, like all that asks. */
    private static final ServerState.Part<Map<Object, Searches>> SEARCHES = ServerState.part(WeakHashMap::new);

    /** The last searches among the same recipes. A reload makes another manager, and some mods change the one in use. */
    private static final class Searches extends LinkedHashMap<Key, List<RecipeHolder<?>>> {
        private static final long serialVersionUID = 1L;
        private final int max;
        @Nullable
        private transient Object recipes;
        private transient int count;

        Searches(int max) {
            super(16, 0.75F, true);
            this.max = max;
        }

        Searches among(Collection<RecipeHolder<?>> now) {
            if (recipes != now || count != now.size()) {
                clear();
                recipes = now;
                count = now.size();
            }
            return this;
        }

        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, List<RecipeHolder<?>>> eldest) {
            return size() > max;
        }
    }

    /** @param withAmounts {@code false} for the last search with these items, whatever their amounts were */
    private record Key(RecipeHolder<?> refused, List<ItemStack> input, boolean withAmounts) {
        static Key of(RecipeHolder<?> refused, RecipeInput input, boolean copy) {
            List<ItemStack> items = new ArrayList<>(input.size());
            for (int slot = 0; slot < input.size(); slot++) {
                items.add(copy ? input.getItem(slot).copy() : input.getItem(slot));
            }
            return new Key(refused, items, true);
        }

        Key withoutAmounts() {
            return new Key(refused, input, false);
        }

        /** Without the components, which are slow to hash. */
        @Override
        public int hashCode() {
            int hash = System.identityHashCode(refused);
            for (ItemStack stack : input) {
                hash = 31 * hash + System.identityHashCode(stack.getItem());
                hash = withAmounts ? 31 * hash + stack.getCount() : hash;
            }
            return hash;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Key key)
                    || refused != key.refused || withAmounts != key.withAmounts || input.size() != key.input.size()) {
                return false;
            }
            for (int slot = 0; slot < input.size(); slot++) {
                ItemStack mine = input.get(slot);
                ItemStack theirs = key.input.get(slot);
                if (withAmounts ? !ItemStack.matches(mine, theirs)
                        : mine.isEmpty() != theirs.isEmpty() || !ItemStack.isSameItemSameComponents(mine, theirs)) {
                    return false;
                }
            }
            return true;
        }
    }

    private NextRecipe() {
    }

    /** @param allowed whether the machine may craft a recipe that fits */
    static <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeHolder<T>> after(
            RecipeHolder<T> refused, I input, ServerLevel level, BlockEntity machine, Predicate<RecipeHolder<T>> allowed) {
        boolean shared = ONLY_ITEMS.contains(input.getClass());
        Searches searches = SEARCHES.get()
                .computeIfAbsent(shared ? level : machine, key -> new Searches(shared ? MAX_SHARED : MAX_FOR_MACHINE))
                .among(level.getRecipeManager().getRecipes());
        Key key = Key.of(refused, input, false);
        List<RecipeHolder<?>> fitting = searches.get(key);
        if (fitting != null) {
            return firstAllowed(fitting, input, level, allowed);
        }
        // The amounts change with every craft, and mostly the same recipe still fits.
        List<RecipeHolder<?>> fittedBefore = searches.get(key.withoutAmounts());
        Optional<RecipeHolder<T>> again =
                fittedBefore == null ? Optional.empty() : firstAllowed(fittedBefore, input, level, allowed);
        if (again.isPresent()) {
            return again;
        }
        fitting = search(refused, input, level);
        Key kept = Key.of(refused, input, true);
        searches.put(kept, fitting);
        searches.put(kept.withoutAmounts(), fitting);
        return firstAllowed(fitting, input, level, allowed);
    }

    /** Whether each one fits is asked again: it can look at more than the items. */
    @SuppressWarnings("unchecked")
    private static <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeHolder<T>> firstAllowed(
            List<RecipeHolder<?>> fitting, I input, ServerLevel level, Predicate<RecipeHolder<T>> allowed) {
        for (RecipeHolder<?> recipe : fitting) {
            // Its type is the one of the refused recipe, which it was searched with.
            RecipeHolder<T> next = (RecipeHolder<T>) recipe;
            if (next.value().matches(input, level) && allowed.test(next)) {
                return Optional.of(next);
            }
        }
        return Optional.empty();
    }

    @SuppressWarnings("unchecked")
    private static <I extends RecipeInput, T extends Recipe<I>> List<RecipeHolder<?>> search(
            RecipeHolder<T> refused, I input, ServerLevel level) {
        RecipeType<T> type = (RecipeType<T>) refused.value().getType();
        List<RecipeHolder<?>> fitting = new ArrayList<>();
        //? if <26 {
        for (RecipeHolder<T> recipe : level.getRecipeManager().getAllRecipesFor(type)) {
        //?} else {
        /*for (RecipeHolder<T> recipe : level.getRecipeManager().recipeMap().byType(type)) {
        *///?}
            if (recipe != refused && recipe.value().matches(input, level)) {
                fitting.add(recipe);
            }
        }
        return List.copyOf(fitting);
    }
}
