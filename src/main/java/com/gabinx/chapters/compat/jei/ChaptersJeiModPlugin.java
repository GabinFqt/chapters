package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.compat.RecipeViewerCompat;
import com.gabinx.chapters.logic.RecipeHideLedger;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Hides locked items, fluids, Mekanism chemicals, locked recipe ids, and recipes that output locked items/fluids/chemicals
 * in JEI once the runtime exists.
 * Kept in this type so the mod can load without JEI (this class is loaded only when JEI scans for {@link JeiPlugin}).
 */
@JeiPlugin
public final class ChaptersJeiModPlugin implements IModPlugin {
    private static final Object LOCK = new Object();

    @Nullable
    private static IJeiRuntime runtime;

    /** JEI runtime once {@link #onRuntimeAvailable} has run. Null on a dedicated server or before JEI starts. */
    @Nullable
    public static IJeiRuntime runtimeOrNull() {
        synchronized (LOCK) {
            return runtime;
        }
    }

    private static final Set<ResourceLocation> lastLockedItems = new LinkedHashSet<>();
    private static final Set<ResourceLocation> lastLockedFluids = new LinkedHashSet<>();
    private static final Set<ResourceLocation> lastLockedChemicals = new LinkedHashSet<>();
    private static final Set<ResourceLocation> lastLockedRecipes = new LinkedHashSet<>();

    /** Item id → ingredient stacks removed from JEI so we can add them back verbatim. */
    private static final Map<ResourceLocation, List<ItemStack>> ingredientSnapshots = new HashMap<>();

    /** Fluid id → ingredient stacks removed from JEI so we can add them back verbatim. */
    private static final Map<ResourceLocation, List<FluidStack>> fluidIngredientSnapshots = new HashMap<>();

    /** Mekanism chemical id → ingredient stacks removed from JEI so we can add them back verbatim. */
    private static final Map<ResourceLocation, List<Object>> chemicalIngredientSnapshots = new HashMap<>();

    /**
     * Locked items, fluids and chemicals whose output recipes are not hidden yet. The ingredients themselves leave
     * JEI at once; the recipe lookups are spread over client ticks, see {@link #hidePendingOutputs}.
     */
    private static final Set<Lock> pendingOutputs = new LinkedHashSet<>();

    /** Every recipe Chapters hides, and why. Nothing else may be unhidden. */
    private static final RecipeHideLedger<Lock, HiddenRecipe> hiddenRecipes = new RecipeHideLedger<>();

    /** Render thread time spent on recipe lookups in one client tick. At least one lock is handled per tick. */
    private static final long LOOKUP_BUDGET_NANOS = 8_000_000L;

    private static boolean tickListenerRegistered;
    private static boolean mekanismFailureLogged;

    /** True while recipes of locked content are still being hidden, a few per client tick. */
    public static boolean hasPendingOutputs() {
        synchronized (LOCK) {
            return !pendingOutputs.isEmpty();
        }
    }

    static void applyLocked(
            Set<ResourceLocation> newLockedItems,
            Set<ResourceLocation> newLockedFluids,
            Set<ResourceLocation> newLockedChemicals,
            Set<ResourceLocation> newLockedRecipes
    ) {
        synchronized (LOCK) {
            if (runtime == null) {
                return;
            }

            IJeiRuntime jei = runtime;
            IIngredientManager ingredients = jei.getIngredientManager();
            IRecipeManager recipeManager = jei.getRecipeManager();
            Optional<IIngredientType<FluidStack>> fluidType = ingredients.getIngredientTypeChecked(FluidStack.class);
            Optional<IIngredientType<Object>> chemicalType = mekanismChemicalIngredientType();

            Set<ResourceLocation> itemsToLock = difference(newLockedItems, lastLockedItems);
            Set<ResourceLocation> itemsToUnlock = difference(lastLockedItems, newLockedItems);
            Set<ResourceLocation> fluidsToLock = difference(newLockedFluids, lastLockedFluids);
            Set<ResourceLocation> fluidsToUnlock = difference(lastLockedFluids, newLockedFluids);
            Set<ResourceLocation> chemicalsToLock = difference(newLockedChemicals, lastLockedChemicals);
            Set<ResourceLocation> chemicalsToUnlock = difference(lastLockedChemicals, newLockedChemicals);
            Set<ResourceLocation> recipesToLock = difference(newLockedRecipes, lastLockedRecipes);
            Set<ResourceLocation> recipesToUnlock = difference(lastLockedRecipes, newLockedRecipes);

            restoreItemIngredientsBatch(ingredients, itemsToUnlock);
            fluidType.ifPresent(type -> restoreFluidIngredientsBatch(ingredients, type, fluidsToUnlock));
            chemicalType.ifPresent(type -> restoreChemicalIngredientsBatch(ingredients, type, chemicalsToUnlock));

            List<Lock> released = new ArrayList<>();
            itemsToUnlock.forEach(id -> released.add(new Lock(LockKind.ITEM, id)));
            fluidsToUnlock.forEach(id -> released.add(new Lock(LockKind.FLUID, id)));
            chemicalsToUnlock.forEach(id -> released.add(new Lock(LockKind.CHEMICAL, id)));
            recipesToUnlock.forEach(id -> released.add(new Lock(LockKind.RECIPE, id)));
            released.forEach(pendingOutputs::remove);
            unhideRecipes(recipeManager, hiddenRecipes.release(released));

            hideRecipesWithIds(jei, recipeManager, recipesToLock);

            hideIngredientsForItemsBatch(ingredients, itemsToLock);
            fluidType.ifPresent(type -> hideIngredientsForFluidsBatch(ingredients, type, fluidsToLock));
            chemicalType.ifPresent(type -> hideIngredientsForChemicalsBatch(ingredients, type, chemicalsToLock));

            itemsToLock.forEach(id -> pendingOutputs.add(new Lock(LockKind.ITEM, id)));
            fluidsToLock.forEach(id -> pendingOutputs.add(new Lock(LockKind.FLUID, id)));
            chemicalsToLock.forEach(id -> pendingOutputs.add(new Lock(LockKind.CHEMICAL, id)));

            replace(lastLockedItems, newLockedItems);
            replace(lastLockedFluids, newLockedFluids);
            replace(lastLockedChemicals, newLockedChemicals);
            replace(lastLockedRecipes, newLockedRecipes);

            // A normal stage change fits in this first slice, so it is complete in the same tick.
            hidePendingOutputs(jei);
        }
    }

    private static Set<ResourceLocation> difference(Set<ResourceLocation> from, Set<ResourceLocation> without) {
        Set<ResourceLocation> left = new LinkedHashSet<>(from);
        left.removeIf(without::contains);
        return left;
    }

    private static void replace(Set<ResourceLocation> target, Set<ResourceLocation> next) {
        target.clear();
        target.addAll(next);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        synchronized (LOCK) {
            if (runtime != null && !pendingOutputs.isEmpty()) {
                hidePendingOutputs(runtime);
            }
        }
    }

    /**
     * Hides every recipe that shows pending content in an output slot, whatever its category, until the tick budget
     * is spent. The cost is one category lookup per lock, plus the categories that really produce it.
     */
    private static void hidePendingOutputs(IJeiRuntime jei) {
        if (pendingOutputs.isEmpty()) {
            return;
        }
        long started = System.nanoTime();
        IRecipeManager recipeManager = jei.getRecipeManager();
        Map<RecipeType<?>, Set<Object>> toHide = new LinkedHashMap<>();
        Iterator<Lock> locks = pendingOutputs.iterator();
        do {
            Lock lock = locks.next();
            locks.remove();
            List<IFocus<?>> foci = outputFoci(jei, lock);
            if (foci.isEmpty()) {
                continue;
            }
            for (IRecipeCategory<?> category
                    : recipeManager.createRecipeCategoryLookup().limitFocus(foci).includeHidden().get().toList()) {
                RecipeType<?> type = category.getRecipeType();
                holdRecipes(
                        type,
                        recipeManager.createRecipeLookup(type).limitFocus(foci).includeHidden().get().toList(),
                        () -> recipeManager.createRecipeLookup(type).limitFocus(foci).get(),
                        recipe -> lock,
                        toHide);
            }
        } while (locks.hasNext() && System.nanoTime() - started < LOOKUP_BUDGET_NANOS);
        toHide.forEach((type, recipes) -> hideRecipesUnchecked(recipeManager, type, recipes));
    }

    /**
     * Records {@code found} in the ledger and queues the recipes that must be hidden now. {@code found} includes
     * hidden recipes, because one that Chapters already hides needs this lock on record too. One that is hidden and
     * not in the ledger was hidden by somebody else (KubeJS, another plugin): it is left alone, now and on unlock.
     * JEI also leaves out by itself the entries of a linked recipe (such as armor trims) whose ingredient is gone.
     */
    private static void holdRecipes(
            RecipeType<?> type,
            List<?> found,
            Supplier<? extends Stream<?>> visibleRecipes,
            Function<Object, Lock> lockOf,
            Map<RecipeType<?>, Set<Object>> toHide
    ) {
        Set<Object> visible = null;
        for (Object recipe : found) {
            HiddenRecipe hidden = new HiddenRecipe(type, recipe);
            if (!hiddenRecipes.holds(hidden)) {
                if (visible == null) {
                    visible = identitySet();
                    visibleRecipes.get().forEach(visible::add);
                }
                if (!visible.contains(recipe)) {
                    continue;
                }
            }
            if (hiddenRecipes.hold(lockOf.apply(recipe), hidden)) {
                toHide.computeIfAbsent(type, key -> identitySet()).add(recipe);
            }
        }
    }

    private static void hideRecipesWithIds(
            IJeiRuntime jei,
            IRecipeManager recipeManager,
            Set<ResourceLocation> idsToLock
    ) {
        if (idsToLock.isEmpty()) {
            return;
        }
        Map<RecipeType<?>, Set<Object>> toHide = new LinkedHashMap<>();
        for (RecipeType<?> type : jei.getJeiHelpers().getAllRecipeTypes().toList()) {
            List<?> found = recipeManager.createRecipeLookup(type).includeHidden().get()
                    .filter(recipe -> recipe instanceof RecipeHolder<?> holder && idsToLock.contains(holder.id()))
                    .toList();
            holdRecipes(
                    type,
                    found,
                    () -> recipeManager.createRecipeLookup(type).get(),
                    recipe -> new Lock(LockKind.RECIPE, ((RecipeHolder<?>) recipe).id()),
                    toHide);
        }
        toHide.forEach((type, recipes) -> hideRecipesUnchecked(recipeManager, type, recipes));
    }

    private static void unhideRecipes(IRecipeManager recipeManager, List<HiddenRecipe> recipes) {
        Map<RecipeType<?>, Set<Object>> byType = new LinkedHashMap<>();
        for (HiddenRecipe hidden : recipes) {
            byType.computeIfAbsent(hidden.type, key -> identitySet()).add(hidden.recipe);
        }
        byType.forEach((type, group) -> unhideRecipesUnchecked(recipeManager, type, group));
    }

    /** JEI tracks hidden recipes by identity, and its unhide tests every hidden recipe against the given collection. */
    private static Set<Object> identitySet() {
        return Collections.newSetFromMap(new IdentityHashMap<>());
    }

    /**
     * Output focuses for one lock: the stacks JEI listed, so each variant (potions, enchanted books) is found, or the
     * plain stack when JEI listed none.
     */
    private static List<IFocus<?>> outputFoci(IJeiRuntime jei, Lock lock) {
        return switch (lock.kind) {
            case ITEM -> {
                List<ItemStack> stacks = new ArrayList<>(ingredientSnapshots.getOrDefault(lock.id, List.of()));
                ItemStack plain = new ItemStack(BuiltInRegistries.ITEM.get(lock.id));
                if (!plain.isEmpty() && stacks.stream().noneMatch(stack -> ItemStack.isSameItemSameComponents(stack, plain))) {
                    stacks.add(plain);
                }
                yield outputFoci(jei, VanillaTypes.ITEM_STACK, stacks);
            }
            case FLUID -> {
                IIngredientType<FluidStack> type =
                        jei.getIngredientManager().getIngredientTypeChecked(FluidStack.class).orElse(null);
                List<FluidStack> stacks = fluidIngredientSnapshots.get(lock.id);
                if (stacks == null) {
                    Fluid fluid = BuiltInRegistries.FLUID.get(lock.id);
                    stacks = fluid == Fluids.EMPTY ? List.of() : List.of(new FluidStack(fluid, 1000));
                }
                yield type == null ? List.of() : outputFoci(jei, type, stacks);
            }
            case CHEMICAL -> {
                IIngredientType<Object> type = mekanismChemicalIngredientType().orElse(null);
                List<Object> stacks = chemicalIngredientSnapshots.get(lock.id);
                if (stacks == null) {
                    Object plain = type == null ? null : chemicalProbeStack(lock.id);
                    stacks = plain == null ? List.of() : List.of(plain);
                }
                yield type == null ? List.of() : outputFoci(jei, type, stacks);
            }
            // Recipe ids are matched directly, see hideRecipesWithIds.
            case RECIPE -> List.of();
        };
    }

    private static <T> List<IFocus<?>> outputFoci(IJeiRuntime jei, IIngredientType<T> type, List<T> stacks) {
        List<IFocus<?>> foci = new ArrayList<>(stacks.size());
        for (T stack : stacks) {
            foci.add(jei.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT, type, stack));
        }
        return foci;
    }

    private static void restoreItemIngredientsBatch(IIngredientManager ingredients, Set<ResourceLocation> itemIds) {
        List<ItemStack> toAdd = takeSnapshots(ingredientSnapshots, itemIds);
        if (!toAdd.isEmpty()) {
            ingredients.addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, toAdd);
        }
    }

    private static void restoreFluidIngredientsBatch(
            IIngredientManager ingredients,
            IIngredientType<FluidStack> fluidType,
            Set<ResourceLocation> fluidIds
    ) {
        List<FluidStack> toAdd = takeSnapshots(fluidIngredientSnapshots, fluidIds);
        if (!toAdd.isEmpty()) {
            ingredients.addIngredientsAtRuntime(fluidType, toAdd);
        }
    }

    private static void hideIngredientsForItemsBatch(IIngredientManager ingredients, Set<ResourceLocation> itemIds) {
        if (itemIds.isEmpty()) {
            return;
        }
        Map<ResourceLocation, List<ItemStack>> stacksById = new LinkedHashMap<>();
        for (ItemStack stack : ingredients.getAllItemStacks()) {
            if (stack.isEmpty()) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (itemIds.contains(id)) {
                stacksById.computeIfAbsent(id, k -> new ArrayList<>()).add(stack);
            }
        }
        if (!stacksById.isEmpty()) {
            ingredients.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, flatten(stacksById));
            putSnapshots(ingredientSnapshots, stacksById);
        }
    }

    private static void hideIngredientsForFluidsBatch(
            IIngredientManager ingredients,
            IIngredientType<FluidStack> fluidType,
            Set<ResourceLocation> fluidIds
    ) {
        if (fluidIds.isEmpty()) {
            return;
        }
        Map<ResourceLocation, List<FluidStack>> stacksById = new LinkedHashMap<>();
        for (FluidStack stack : ingredients.getAllIngredients(fluidType)) {
            if (stack.isEmpty()) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.FLUID.getKey(stack.getFluid());
            if (fluidIds.contains(id)) {
                stacksById.computeIfAbsent(id, k -> new ArrayList<>()).add(stack);
            }
        }
        if (!stacksById.isEmpty()) {
            ingredients.removeIngredientsAtRuntime(fluidType, flatten(stacksById));
            putSnapshots(fluidIngredientSnapshots, stacksById);
        }
    }

    private static <T> List<T> takeSnapshots(Map<ResourceLocation, List<T>> snapshots, Set<ResourceLocation> ids) {
        List<T> taken = new ArrayList<>();
        for (ResourceLocation id : ids) {
            List<T> stacks = snapshots.remove(id);
            if (stacks != null) {
                taken.addAll(stacks);
            }
        }
        return taken;
    }

    private static <T> void putSnapshots(Map<ResourceLocation, List<T>> snapshots, Map<ResourceLocation, List<T>> stacksById) {
        stacksById.forEach((id, stacks) -> snapshots.put(id, List.copyOf(stacks)));
    }

    private static <T> List<T> flatten(Map<ResourceLocation, List<T>> stacksById) {
        List<T> all = new ArrayList<>();
        stacksById.values().forEach(all::addAll);
        return all;
    }

    private static Optional<IIngredientType<Object>> mekanismChemicalIngredientType() {
        if (!ModList.get().isLoaded("mekanism")) {
            return Optional.empty();
        }
        try {
            Class<?> mz = Class.forName("mekanism.client.recipe_viewer.jei.MekanismJEI");
            Object type = mz.getField("TYPE_CHEMICAL").get(null);
            @SuppressWarnings("unchecked")
            IIngredientType<Object> cast = (IIngredientType<Object>) type;
            return Optional.of(cast);
        } catch (ReflectiveOperationException | ClassCastException | LinkageError e) {
            logMekanismFailure(e);
            return Optional.empty();
        }
    }

    /** Resolves Mekanism's stack helper once per batch; {@code null} when Mekanism's JEI integration is missing. */
    @Nullable
    private static Function<Object, ResourceLocation> chemicalIdResolver() {
        try {
            Class<?> mz = Class.forName("mekanism.client.recipe_viewer.jei.MekanismJEI");
            Object helper = mz.getField("CHEMICAL_STACK_HELPER").get(null);
            Class<?> cs = Class.forName("mekanism.api.chemical.ChemicalStack");
            Method getId = helper.getClass().getMethod("getResourceLocation", cs);
            return ingredient -> {
                try {
                    return getId.invoke(helper, ingredient) instanceof ResourceLocation rl ? rl : null;
                } catch (ReflectiveOperationException | IllegalArgumentException e) {
                    logMekanismFailure(e);
                    return null;
                }
            };
        } catch (ReflectiveOperationException | ClassCastException | LinkageError e) {
            logMekanismFailure(e);
            return null;
        }
    }

    @Nullable
    private static Object chemicalProbeStack(ResourceLocation chemicalId) {
        try {
            Class<?> api = Class.forName("mekanism.api.MekanismAPI");
            Registry<?> registry = (Registry<?>) api.getField("CHEMICAL_REGISTRY").get(null);
            // A stage may list a chemical that is not installed: nothing to hide, and nothing wrong with Mekanism.
            if (!registry.containsKey(chemicalId)) {
                return null;
            }
            Class<?> chemicalClass = Class.forName("mekanism.api.chemical.Chemical");
            Class<?> stackClass = Class.forName("mekanism.api.chemical.ChemicalStack");
            return stackClass.getConstructor(chemicalClass, long.class).newInstance(registry.get(chemicalId), 1L);
        } catch (ReflectiveOperationException | ClassCastException | LinkageError e) {
            logMekanismFailure(e);
            return null;
        }
    }

    /** Once per game: a Mekanism update that moves these classes would otherwise fail on every refresh. */
    private static void logMekanismFailure(Throwable cause) {
        if (!mekanismFailureLogged) {
            mekanismFailureLogged = true;
            Chapters.LOGGER.warn(
                    "Could not read Mekanism's JEI integration. Locked chemicals may stay visible in JEI.", cause);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void restoreChemicalIngredientsBatch(
            IIngredientManager ingredients,
            IIngredientType<Object> chemicalType,
            Set<ResourceLocation> chemicalIds
    ) {
        List<Object> toAdd = takeSnapshots(chemicalIngredientSnapshots, chemicalIds);
        if (!toAdd.isEmpty()) {
            ingredients.addIngredientsAtRuntime((IIngredientType) chemicalType, (List) toAdd);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void hideIngredientsForChemicalsBatch(
            IIngredientManager ingredients,
            IIngredientType<Object> chemicalType,
            Set<ResourceLocation> chemicalIds
    ) {
        if (chemicalIds.isEmpty()) {
            return;
        }
        Function<Object, ResourceLocation> idOf = chemicalIdResolver();
        if (idOf == null) {
            return;
        }
        Map<ResourceLocation, List<Object>> stacksById = new LinkedHashMap<>();
        for (Object stack : ingredients.getAllIngredients((IIngredientType) chemicalType)) {
            ResourceLocation id = idOf.apply(stack);
            if (id != null && chemicalIds.contains(id)) {
                stacksById.computeIfAbsent(id, k -> new ArrayList<>()).add(stack);
            }
        }
        if (!stacksById.isEmpty()) {
            ingredients.removeIngredientsAtRuntime((IIngredientType) chemicalType, (List) flatten(stacksById));
            putSnapshots(chemicalIngredientSnapshots, stacksById);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void hideRecipesUnchecked(IRecipeManager mgr, RecipeType<?> recipeType, Collection<?> recipes) {
        if (!recipes.isEmpty()) {
            mgr.hideRecipes((RecipeType) recipeType, (Collection) recipes);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void unhideRecipesUnchecked(IRecipeManager mgr, RecipeType<?> recipeType, Collection<?> recipes) {
        if (!recipes.isEmpty()) {
            mgr.unhideRecipes((RecipeType) recipeType, (Collection) recipes);
        }
    }

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "chapters_main");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        synchronized (LOCK) {
            runtime = jeiRuntime;
            if (!tickListenerRegistered) {
                tickListenerRegistered = true;
                NeoForge.EVENT_BUS.addListener(ChaptersJeiModPlugin::onClientTick);
            }
            // Apply whatever StageManager + ClientStageCache already know (handles sync-before-JEI order).
            RecipeViewerCompat.refresh();
        }
    }

    @Override
    public void onRuntimeUnavailable() {
        synchronized (LOCK) {
            runtime = null;
            lastLockedItems.clear();
            lastLockedFluids.clear();
            lastLockedChemicals.clear();
            lastLockedRecipes.clear();
            ingredientSnapshots.clear();
            fluidIngredientSnapshots.clear();
            chemicalIngredientSnapshots.clear();
            pendingOutputs.clear();
            hiddenRecipes.clear();
        }
    }

    private enum LockKind {
        ITEM, FLUID, CHEMICAL, RECIPE
    }

    /** One reason to hide recipes: a locked item, fluid or chemical (as an output), or a locked recipe id. */
    private record Lock(LockKind kind, ResourceLocation id) {
    }

    /** A recipe of one category, compared by identity like JEI does: two recipes may share an id. */
    private record HiddenRecipe(RecipeType<?> type, Object recipe) {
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
