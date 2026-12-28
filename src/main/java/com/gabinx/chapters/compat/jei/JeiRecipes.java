package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.compat.RecipeHash;
import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.RecipeHider;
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

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

/** The recipes of one JEI runtime, as {@link RecipeHider} sees them. */
final class JeiRecipes implements RecipeHider.Viewer<Lock, RecipeType<?>, Object> {
    /** Render thread time spent on recipes in one client tick. */
    private static final long BUDGET_NANOS = 8_000_000L;
    /** The same for the lookups after a pass. The locked items are out of the list, so nobody waits for them. */
    private static final long CHECK_BUDGET_NANOS = 4_000_000L;

    private final IJeiRuntime jei;
    private final IRecipeManager manager;
    private final Map<ContentKind, JeiContent<?>> contents;
    private final JeiOutputs outputs;
    @Nullable
    private final JeiAddOns addOns;
    private final JeiCompleteLocks completeLocks;
    private final RecipeHider<Lock, RecipeType<?>, Object> hider =
            new RecipeHider<>(this, BUDGET_NANOS, CHECK_BUDGET_NANOS, System::nanoTime);

    JeiRecipes(IJeiRuntime jei, Map<ContentKind, JeiContent<?>> contents) {
        this.jei = jei;
        this.manager = jei.getRecipeManager();
        this.contents = contents;
        ClientLevel level = Minecraft.getInstance().level;
        RecipeHash hash = new RecipeHash(level.registryAccess());
        this.outputs = new JeiOutputs(jei, contents, level.registryAccess(), hash);
        this.addOns = JeiAddOns.of(manager);
        this.completeLocks = new JeiCompleteLocks(level.getRecipeManager().getRecipes(), hash);
    }

    boolean isBusy() {
        return hider.isBusy();
    }

    boolean isChecking() {
        return hider.isChecking();
    }

    void work() {
        hider.runSlice();
    }

    void show(ClientStageView.Hidden unlocked) {
        List<Lock> locks = new ArrayList<>();
        unlocked.ids().keySet().forEach(kind -> locks.addAll(locks(kind, unlocked)));
        hider.show(locks);
    }

    /** Hides the recipes with these ids at once: one pass over all recipes, however many ids there are. */
    void hideIds(Set<ResourceLocation> ids) {
        if (ids.isEmpty()) {
            return;
        }
        hider.hideNow(ids.stream().map(id -> new Lock(ContentKind.RECIPE, id)).toList(), finds -> {
            for (RecipeType<?> type : types()) {
                finds.found(
                        type,
                        manager.createRecipeLookup(type).includeHidden().get()
                                .filter(recipe -> recipe instanceof RecipeHolder<?> holder && ids.contains(holder.id()))
                                .toList(),
                        () -> visibleRecipes(type),
                        recipe -> new Lock(ContentKind.RECIPE, ((RecipeHolder<?>) recipe).id()));
            }
        });
    }

    /** Hides every recipe that shows locked content in an output slot, whatever its category. Takes some ticks. */
    void hideOutputs(ClientStageView.Hidden locked) {
        contents.keySet().forEach(kind -> hider.hide(locks(kind, locked)));
    }

    private static List<Lock> locks(ContentKind kind, ClientStageView.Hidden hidden) {
        return hidden.of(kind).stream().map(id -> new Lock(kind, id)).toList();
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
     */
    @Override
    public Collection<Object> visibleRecipes(RecipeType<?> type) {
        return manager.createRecipeLookup(type).get().<Object>map(recipe -> recipe).toList();
    }

    @Override
    public Collection<Lock> outputs(RecipeType<?> type, Object recipe) {
        return outputs.of(type, recipe);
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
            addOns.recipes(manager, foci).forEach((type, recipes) -> finds.found(
                    type,
                    recipes,
                    () -> manager.createRecipeLookup(type).limitFocus(foci).get().toList(),
                    recipe -> lock));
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
                    manager.createRecipeLookup(type).limitFocus(foci).includeHidden().get().toList(),
                    () -> manager.createRecipeLookup(type).limitFocus(foci).get().toList(),
                    recipe -> lock);
        }
    }

    @Override
    public void hide(RecipeType<?> type, Collection<Object> recipes) {
        change(manager::hideRecipes, type, recipes);
    }

    @Override
    public void show(RecipeType<?> type, Collection<Object> recipes) {
        change(manager::unhideRecipes, type, recipes);
    }

    /** The recipes were read from {@code type}, so the unchecked casts hold. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void change(BiConsumer<RecipeType, Collection> call, RecipeType<?> type, Collection<?> recipes) {
        call.accept(type, recipes);
    }
}
