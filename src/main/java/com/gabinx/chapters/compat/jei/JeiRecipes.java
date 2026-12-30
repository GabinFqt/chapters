package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.compat.RecipeHash;
import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.HiddenChange;
import com.gabinx.chapters.logic.RecipeHider;
import com.google.common.collect.Lists;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

//? if >=26 {
/*import java.util.Iterator;
*///?}

/** The recipes of one JEI runtime, as {@link RecipeHider} sees them. */
final class JeiRecipes implements RecipeHider.Viewer<Lock, RecipeType<?>, Object> {
    /** Render thread time in one client tick for the lookups after a pass. Everything else is done: nobody waits for them. */
    private static final long CHECK_BUDGET_NANOS = 4_000_000L;
    private static final int TOLD_AT_ONCE = 1_000;

    private final IJeiRuntime jei;
    private final IRecipeManager manager;
    private final Map<ContentKind, JeiContent<?>> contents;
    private final JeiOutputs outputs;
    @Nullable
    private final JeiAddOns addOns;
    private final JeiCompleteLocks completeLocks;
    private final RecipeHider<Lock, RecipeType<?>, Object> hider =
            new RecipeHider<>(this, System::nanoTime);
    /** The changes that {@link #hider} does not know yet, in their order. */
    private final Deque<Runnable> toTell = new ArrayDeque<>();
    /** Locked recipe ids that were not looked for in every category yet, and the categories left. */
    private final Set<ResourceLocation> idsToHide = new HashSet<>();
    private final Deque<RecipeType<?>> typesToSearch = new ArrayDeque<>();

    JeiRecipes(IJeiRuntime jei, Map<ContentKind, JeiContent<?>> contents) {
        this.jei = jei;
        this.manager = jei.getRecipeManager();
        this.contents = contents;
        ClientLevel level = Minecraft.getInstance().level;
        RecipeHash hash = new RecipeHash(level.registryAccess());
        //? if <26 {
        this.outputs = new JeiOutputs(jei, contents, level.registryAccess(), hash);
        this.addOns = JeiAddOns.of(manager);
        this.completeLocks = new JeiCompleteLocks(level.getRecipeManager().getRecipes(), hash);
        //?} else {
        /*this.outputs = new JeiOutputs(jei, contents, hash);
        this.addOns = JeiAddOns.of(manager);
        this.completeLocks = new JeiCompleteLocks(allRecipes(), hash);
    }

    /^* Read type by type, when it gets there. A client has no other list: the game no longer sends it the recipes. ^/
    private Iterator<RecipeHolder<?>> allRecipes() {
        return types().stream()
                .flatMap(type -> recipes(type).stream())
                .<RecipeHolder<?>>mapMulti((recipe, out) -> {
                    if (recipe instanceof RecipeHolder<?> holder) {
                        out.accept(holder);
                    }
                })
                .iterator();
        *///?}
    }

    boolean isBusy() {
        return hasToPrepare() || hasIdsToHide() || hider.isBusy();
    }

    boolean isChecking() {
        return hider.isChecking();
    }

    void work(long budgetNanos) {
        hider.runSlice(budgetNanos);
    }

    void check() {
        hider.runCheckSlice(CHECK_BUDGET_NANOS);
    }

    /** Notes the change. {@link #prepare}, {@link #hideSomeIds} and {@link #work} do it, in this order. */
    void follow(HiddenChange change) {
        ClientStageView.Hidden unlocked = change.toShow();
        ClientStageView.Hidden locked = change.toHide();
        for (ContentKind kind : unlocked.ids().keySet()) {
            tell(kind, unlocked, hider::show);
        }
        List<Lock> unlockedVariants = variantLocks(unlocked);
        List<Lock> lockedVariants = variantLocks(locked);
        toTell.add(() -> hider.show(unlockedVariants));
        // Every recipe that shows locked content in an output slot, whatever its category.
        for (ContentKind kind : contents.keySet()) {
            tell(kind, locked, hider::hide);
        }
        toTell.add(() -> hider.hide(lockedVariants));

        idsToHide.removeAll(unlocked.of(ContentKind.RECIPE));
        Set<ResourceLocation> newIds = locked.of(ContentKind.RECIPE);
        if (!newIds.isEmpty()) {
            idsToHide.addAll(newIds);
            typesToSearch.clear();
            typesToSearch.addAll(types());
        }
    }

    private void tell(ContentKind kind, ClientStageView.Hidden hidden, Consumer<List<Lock>> hider) {
        for (List<ResourceLocation> part : Lists.partition(List.copyOf(hidden.of(kind)), TOLD_AT_ONCE)) {
            toTell.add(() -> hider.accept(part.stream().map(id -> new Lock(kind, id)).toList()));
        }
    }

    boolean hasToPrepare() {
        return !toTell.isEmpty();
    }

    /** Gives a part of the change to the hider. Thousands of locks at once would take some milliseconds. */
    void prepare() {
        toTell.remove().run();
    }

    boolean hasIdsToHide() {
        return !typesToSearch.isEmpty();
    }

    /** Hides the recipes of one category that have a locked id: one pass over them, however many ids there are. */
    void hideSomeIds() {
        RecipeType<?> type = typesToSearch.remove();
        List<Object> found = idsToHide.isEmpty() ? List.of() : recipes(type).stream()
                .filter(recipe -> recipe instanceof RecipeHolder<?> holder && idsToHide.contains(holder.id()))
                .toList();
        if (!found.isEmpty()) {
            List<Lock> locks = found.stream().map(JeiRecipes::idLock).distinct().toList();
            hider.hideNow(locks, finds -> finds.found(type, found, () -> visibleRecipes(type, found), JeiRecipes::idLock));
        }
        if (typesToSearch.isEmpty()) {
            idsToHide.clear();
        }
    }

    private static Lock idLock(Object recipe) {
        //? if <26 {
        return new Lock(ContentKind.RECIPE, ((RecipeHolder<?>) recipe).id());
        //?} else {
        /*return new Lock(ContentKind.RECIPE, ((RecipeHolder<?>) recipe).id().identifier());
        *///?}
    }

    private static List<Lock> variantLocks(ClientStageView.Hidden hidden) {
        List<Lock> locks = new ArrayList<>();
        hidden.variants().forEach((id, variants) ->
                variants.forEach(variant -> locks.add(new Lock(ContentKind.ITEM, id, variant))));
        return locks;
    }

    @Override
    public boolean canReadOutputs() {
        return JeiOutputs.SUPPORTED;
    }

    @Override
    public List<RecipeType<?>> types() {
        return jei.getJeiHelpers().getAllRecipeTypes().toList();
    }

    @Override
    public List<Object> recipes(RecipeType<?> type) {
        return manager.createRecipeLookup(type).includeHidden().get().<Object>map(recipe -> recipe).toList();
    }

    /**
     * JEI also leaves out by itself the entries of a linked recipe (such as armor trims) whose ingredient is gone.
     * <p>
     * It answers recipe by recipe, in the order of {@link #recipes}, and needs 8 ms for each of its firework star samples:
     * it builds their pages again. They come last, so the question ends before them, and they count as visible.
     */
    @Override
    public Collection<Object> visibleRecipes(RecipeType<?> type, List<Object> asked) {
        List<Object> visible = new ArrayList<>(asked.size());
        Object last = null;
        for (Object recipe : asked) {
            if (isSampleOfJei(recipe)) {
                visible.add(recipe);
            } else {
                last = recipe;
            }
        }
        if (last != null) {
            Object end = last;
            // The predicate runs once for each recipe, until it has met the last one.
            manager.createRecipeLookup(type).get().takeWhile(recipe -> {
                visible.add(recipe);
                return recipe != end;
            }).forEach(recipe -> { });
        }
        return visible;
    }

    private static boolean isSampleOfJei(Object recipe) {
        return recipe instanceof RecipeHolder<?> holder && holder.id().getPath().contains("/jei_samples/");
    }

    @Override
    public Collection<Lock> outputs(RecipeType<?> type, Object recipe) {
        return outputs.of(type, recipe);
    }

    /** The memory of the outputs only has ids, so that it holds whatever the locks are. */
    @Override
    public boolean isFoundByPass(Lock lock) {
        return lock.variant() == null;
    }

    @Override
    public void passDone() {
        outputs.passDone();
    }

    @Override
    public boolean mayHaveUnlistedRecipes() {
        return addOns == null || !addOns.isEmpty();
    }

    @Override
    public void lookUpUnlisted(Lock lock, RecipeHider.Finds<Lock, RecipeType<?>, Object> finds) {
        if (addOns == null) {
            lookUp(lock, finds);
            return;
        }
        List<IFocus<?>> foci = contents.get(lock.kind()).outputFoci(lock.id());
        if (!foci.isEmpty()) {
            //? if <26 {
            addOns.recipes(manager, foci).forEach((type, recipes) -> finds.found(
                    type,
                    recipes,
                    () -> manager.createRecipeLookup(type).limitFocus(foci).get().toList(),
                    recipe -> lock));
            //?} else {
            /*addOns.recipes(foci).forEach((type, recipes) -> finds.found(
                    type,
                    recipes,
                    () -> manager.createRecipeLookup(type).limitFocus(foci).get().toList(),
                    recipe -> lock));
            *///?}
        }
    }

    @Override
    @Nullable
    public Set<Lock> completeLocks() {
        return completeLocks.step();
    }

    /** One category lookup, plus the categories that really produce the content. */
    @Override
    public void lookUp(Lock lock, RecipeHider.Finds<Lock, RecipeType<?>, Object> finds) {
        List<IFocus<?>> foci = contents.get(lock.kind()).outputFoci(lock.id());
        if (foci.isEmpty()) {
            return;
        }
        for (IRecipeCategory<?> category : manager.createRecipeCategoryLookup().limitFocus(foci).includeHidden().get().toList()) {
            RecipeType<?> type = category.getRecipeType();
            finds.found(
                    type,
                    manager.createRecipeLookup(type).limitFocus(foci).includeHidden().get()
                            // The plain stack also finds recipes of the item that make a stack without a lock.
                            .filter(recipe -> lock.variant() == null || outputs.makes(type, recipe, lock))
                            .toList(),
                    () -> manager.createRecipeLookup(type).limitFocus(foci).get().toList(),
                    recipe -> lock);
        }
    }

    @Override
    public void hide(RecipeType<?> type, Collection<Object> recipes) {
        manager.hideRecipes(typed(type), recipes);
    }

    @Override
    public void show(RecipeType<?> type, Collection<Object> recipes) {
        manager.unhideRecipes(typed(type), recipes);
    }

    /** The recipes were read from {@code type}, so the unchecked cast holds. */
    @SuppressWarnings("unchecked")
    private static RecipeType<Object> typed(RecipeType<?> type) {
        return (RecipeType<Object>) type;
    }
}
