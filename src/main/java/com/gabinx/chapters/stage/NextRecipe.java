package com.gabinx.chapters.stage;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * The game stops at the first recipe that fits. When that one is locked, another one can fit the same items: this looks
 * for the first that the machine may craft.
 * <p>
 * Only a refused machine comes here, but it does on every tick, and the search goes through all recipes of the type. So
 * each machine keeps what it was told, and searches again when its items or somebody's stages have changed, or after some
 * seconds: the recipe may look at something else.
 */
final class NextRecipe {
    private static final int SEARCH_AGAIN_TICKS = 100;
    /** For a machine that asks for several of its slots in turn. */
    private static final int MAX_ANSWERS = 9;

    /** By identity, and only for machines that still exist. Server thread only, like all that asks. */
    private static final ServerState.Part<Map<BlockEntity, Deque<Answer>>> ANSWERS = ServerState.part(WeakHashMap::new);

    /** @param next {@code null} when no other recipe fits, or all are locked */
    private record Answer(
            RecipeHolder<?> refused,
            List<ItemStack> input,
            @Nullable RecipeHolder<?> next,
            int ownerRevision,
            long searchAgainAt) {
        boolean isFor(RecipeHolder<?> recipe, RecipeInput now) {
            if (refused != recipe || input.size() != now.size()) {
                return false;
            }
            for (int slot = 0; slot < input.size(); slot++) {
                if (!ItemStack.matches(input.get(slot), now.getItem(slot))) {
                    return false;
                }
            }
            return true;
        }
    }

    private NextRecipe() {
    }

    /** @param allowed whether the machine may craft a recipe that fits */
    @SuppressWarnings("unchecked")
    static <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeHolder<T>> after(
            RecipeHolder<T> refused, I input, ServerLevel level, BlockEntity machine, Predicate<RecipeHolder<T>> allowed) {
        Deque<Answer> answers = ANSWERS.get().computeIfAbsent(machine, key -> new ArrayDeque<>());
        long now = level.getGameTime();
        int revision = OwnerRevision.now();
        for (Answer answer : answers) {
            if (answer.refused != refused) {
                continue;
            }
            // Its type is the one of the refused recipe, which it was searched with.
            RecipeHolder<T> next = (RecipeHolder<T>) answer.next;
            // The amounts change with every craft, and the recipe still fits.
            if (next != null && next.value().matches(input, level) && allowed.test(next)) {
                return Optional.of(next);
            }
            if (next == null && answer.ownerRevision == revision && now < answer.searchAgainAt && answer.isFor(refused, input)) {
                return Optional.empty();
            }
        }
        Optional<RecipeHolder<T>> found = search(refused, input, level, allowed);
        answers.removeIf(answer -> answer.isFor(refused, input));
        answers.addFirst(new Answer(refused, copyOf(input), found.orElse(null), revision, now + SEARCH_AGAIN_TICKS));
        if (answers.size() > MAX_ANSWERS) {
            answers.removeLast();
        }
        return found;
    }

    @SuppressWarnings("unchecked")
    private static <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeHolder<T>> search(
            RecipeHolder<T> refused, I input, ServerLevel level, Predicate<RecipeHolder<T>> allowed) {
        RecipeType<T> type = (RecipeType<T>) refused.value().getType();
        for (RecipeHolder<T> recipe : level.getRecipeManager().getAllRecipesFor(type)) {
            if (recipe != refused && recipe.value().matches(input, level) && allowed.test(recipe)) {
                return Optional.of(recipe);
            }
        }
        return Optional.empty();
    }

    private static List<ItemStack> copyOf(RecipeInput input) {
        List<ItemStack> copy = new ArrayList<>(input.size());
        for (int slot = 0; slot < input.size(); slot++) {
            copy.add(input.getItem(slot).copy());
        }
        return copy;
    }
}
