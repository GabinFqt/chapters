package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.logic.BatchSize;
import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.HiddenChange;
import com.gabinx.chapters.logic.ItemVariant;
import com.gabinx.chapters.logic.ListedStacks;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Hides and shows the ingredients of one kind in one JEI runtime. The kinds differ only by their {@link Stacks};
 * {@link JeiContents} has one for each.
 * <p>
 * JEI takes some microseconds for each ingredient that leaves or comes back, so {@link #work} hands them over in batches.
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

        /** Whether a lock on some stacks of an id, not on the id itself, is on this one. */
        default boolean isVariantLocked(ClientStageView.Hidden locks, ResourceLocation id, T stack) {
            return false;
        }

        /** Whether this lock on some stacks is on this one. */
        default boolean matches(ItemVariant variant, T stack) {
            return false;
        }
    }

    /** In one call to JEI, even when the budget is spent: a normal stage change is complete at once. */
    private static final int SMALLEST_BATCH = 256;
    /** A hash lookup each, so this many take less than a millisecond. */
    private static final int SEARCHED_AT_ONCE = 1_000;

    private final IJeiRuntime jei;
    private final ContentKind kind;
    private final Stacks<T> stacks;
    private final ListedStacks<ResourceLocation, T> listed;
    private final BatchSize toRemove = new BatchSize(SMALLEST_BATCH);
    private final BatchSize toAdd = new BatchSize(SMALLEST_BATCH);

    JeiContent(IJeiRuntime jei, ContentKind kind, Stacks<T> stacks) {
        this.jei = jei;
        this.kind = kind;
        this.stacks = stacks;
        this.listed = new ListedStacks<>(stacks::idOf);
    }

    /** Notes what has to leave JEI and what may come back. {@link #work} does it. */
    void follow(HiddenChange change, ClientStageView.Hidden next) {
        Set<ResourceLocation> ids = new HashSet<>(change.toHide().of(kind));
        ids.addAll(change.toShow().of(kind));
        if (kind == ContentKind.ITEM) {
            ids.addAll(change.toHide().variants().keySet());
            ids.addAll(change.toShow().variants().keySet());
        }
        Set<ResourceLocation> locked = next.of(kind);
        listed.follow(ids, jei.getIngredientManager().getAllIngredients(stacks.type()),
                (id, stack) -> locked.contains(id) || stacks.isVariantLocked(next, id, stack));
    }

    boolean isBusy() {
        return !listed.isSettled();
    }

    /** One part of the search in JEI's list, or one call to JEI, about as long as the time that is left. */
    void work(long nanosLeft) {
        if (listed.isSearching()) {
            listed.search(SEARCHED_AT_ONCE);
            return;
        }
        // Locked content first: until it is gone, the player sees it.
        List<T> leaving = listed.takeLeaving(toRemove.within(nanosLeft));
        if (!leaving.isEmpty()) {
            timed(toRemove, leaving, gone -> jei.getIngredientManager().removeIngredientsAtRuntime(stacks.type(), gone));
            return;
        }
        List<T> returning = listed.takeReturning(toAdd.within(nanosLeft));
        if (!returning.isEmpty()) {
            timed(toAdd, returning, back -> jei.getIngredientManager().addIngredientsAtRuntime(stacks.type(), back));
        }
    }

    private static <T> void timed(BatchSize size, List<T> batch, Consumer<List<T>> call) {
        long started = System.nanoTime();
        call.accept(batch);
        size.took(batch.size(), System.nanoTime() - started);
    }

    /** The id that locks use, or {@code null} when the ingredient is of another kind. */
    @Nullable
    ResourceLocation idOf(ITypedIngredient<?> ingredient) {
        return ingredient.getIngredient(stacks.type()).map(stacks::idOf).orElse(null);
    }

    /** Whether the ingredient is of this kind, has this id, and is one of the stacks that the lock is on. */
    boolean matches(ItemVariant variant, ResourceLocation id, ITypedIngredient<?> ingredient) {
        return ingredient.getIngredient(stacks.type())
                .filter(stack -> id.equals(stacks.idOf(stack)) && stacks.matches(variant, stack))
                .isPresent();
    }

    /**
     * What to look recipes up with, once the id is hidden: the stacks JEI listed, so that each variant (potions,
     * enchanted books) is found, and the plain stack when none of them stands for it.
     */
    List<IFocus<?>> outputFoci(ResourceLocation id) {
        List<T> outputs = new ArrayList<>(listed.locked(id));
        T plain = stacks.plain(id);
        if (plain != null && outputs.stream().noneMatch(stack -> stacks.standsFor(stack, plain))) {
            outputs.add(plain);
        }
        List<IFocus<?>> foci = new ArrayList<>(outputs.size());
        for (T output : outputs) {
            foci.add(jei.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT, stacks.type(), output));
        }
        return foci;
    }
}
