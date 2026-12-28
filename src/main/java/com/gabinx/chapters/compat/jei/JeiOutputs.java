package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.compat.RecipeHash;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.OutputMemory;
import com.google.common.hash.HashCode;
import mezz.jei.api.ingredients.IIngredientSupplier;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.SmokingRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What each recipe of one JEI runtime outputs, as the locks that would hide it.
 * <p>
 * The recipes of the vanilla stations tell it themselves. For any other recipe JEI has to build its layout, which is
 * the slow part of a pass. The answer is kept for this runtime, and in {@link #KNOWN} for the next ones.
 */
final class JeiOutputs {
    /** False with an older JEI, which cannot list the ingredients of a recipe. */
    static final boolean SUPPORTED = canListIngredients();

    /** JEI shows the one result of these. A subclass may show more, so the class has to be the same. */
    private static final Set<Class<?>> ONE_RESULT = Set.of(
            ShapedRecipe.class, ShapelessRecipe.class, SmeltingRecipe.class, BlastingRecipe.class, SmokingRecipe.class,
            CampfireCookingRecipe.class, StonecutterRecipe.class);

    /** Until the game closes. Never on disk: a layout also depends on the version and the options of each mod. */
    private static final OutputMemory<Name, HashCode, List<Lock>> KNOWN = new OutputMemory<>();

    private record Name(ResourceLocation type, ResourceLocation id) {
    }

    private final IRecipeManager manager;
    private final Map<ContentKind, JeiContent<?>> contents;
    private final RegistryAccess registries;
    private final RecipeHash hash;
    private final Map<RecipeType<?>, Map<Object, List<Lock>>> built = new HashMap<>();
    private boolean firstPass = true;
    private boolean warned;
    private boolean canAskForOneRole = true;

    JeiOutputs(IJeiRuntime jei, Map<ContentKind, JeiContent<?>> contents, RegistryAccess registries, RecipeHash hash) {
        this.manager = jei.getRecipeManager();
        this.contents = contents;
        this.registries = registries;
        this.hash = hash;
    }

    private static boolean canListIngredients() {
        try {
            IRecipeManager.class.getMethod("getRecipeIngredients", IRecipeCategory.class, Object.class, Set.class);
            return true;
        } catch (NoSuchMethodException | LinkageError e) {
            return false;
        }
    }

    List<Lock> of(RecipeType<?> type, Object recipe) {
        if (recipe instanceof RecipeHolder<?> holder
                && ONE_RESULT.contains(holder.value().getClass())
                && type.getUid().getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)) {
            ItemStack result = holder.value().getResultItem(registries);
            return result.isEmpty() ? List.of() : List.of(new Lock(ContentKind.ITEM, BuiltInRegistries.ITEM.getKey(result.getItem())));
        }
        return built.computeIfAbsent(type, key -> new IdentityHashMap<>())
                .computeIfAbsent(recipe, key -> knownOrFromLayout(type, recipe));
    }

    /** Whether the recipe outputs a stack that this lock on some stacks of an item is on. True when nobody can tell. */
    boolean makes(RecipeType<?> type, Object recipe, Lock lock) {
        if (!SUPPORTED || lock.variant() == null) {
            return true;
        }
        JeiContent<?> content = contents.get(lock.kind());
        try {
            return ingredients(type, recipe).getIngredients(RecipeIngredientRole.OUTPUT).stream()
                    .anyMatch(output -> content.matches(lock.variant(), lock.id(), output));
        } catch (RuntimeException | LinkageError e) {
            warn(type, e);
            return false;
        }
    }

    void passDone() {
        // A later pass of this runtime finds everything in the map above and asks KNOWN for nothing.
        if (firstPass) {
            firstPass = false;
            KNOWN.forgetUnused();
        }
    }

    private List<Lock> knownOrFromLayout(RecipeType<?> type, Object recipe) {
        HashCode content = recipe instanceof RecipeHolder<?> holder ? hash.of(holder.value()) : null;
        if (content == null) {
            return fromLayout(type, recipe);
        }
        Name name = new Name(type.getUid(), ((RecipeHolder<?>) recipe).id());
        Optional<List<Lock>> known = KNOWN.find(name, content);
        if (known.isPresent()) {
            return known.get();
        }
        List<Lock> outputs = fromLayout(type, recipe);
        KNOWN.remember(name, content, outputs);
        return outputs;
    }

    private List<Lock> fromLayout(RecipeType<?> type, Object recipe) {
        try {
            Set<Lock> locks = new LinkedHashSet<>();
            for (ITypedIngredient<?> output : ingredients(type, recipe).getIngredients(RecipeIngredientRole.OUTPUT)) {
                contents.forEach((kind, content) -> {
                    ResourceLocation id = content.idOf(output);
                    if (id != null) {
                        locks.add(new Lock(kind, id));
                    }
                });
            }
            return List.copyOf(locks);
        } catch (RuntimeException | LinkageError e) {
            warn(type, e);
            return List.of();
        }
    }

    private void warn(RecipeType<?> type, Throwable e) {
        if (!warned) {
            warned = true;
            Chapters.LOGGER.warn("Could not read the outputs of a recipe of {}. JEI may still show it while they are locked",
                    type.getUid(), e);
        }
    }

    /** What JEI itself does for each recipe when it starts. The recipe was read from {@code type}, so the cast holds. */
    @SuppressWarnings("unchecked")
    private <T> IIngredientSupplier ingredients(RecipeType<T> type, Object recipe) {
        if (canAskForOneRole) {
            try {
                return manager.getRecipeIngredients(
                        manager.getRecipeCategory(type), (T) recipe, Set.of(RecipeIngredientRole.OUTPUT));
            } catch (NoSuchMethodError e) {
                // JEI has it since 19.69.
                canAskForOneRole = false;
            }
        }
        return manager.getRecipeIngredients(manager.getRecipeCategory(type), (T) recipe);
    }
}
