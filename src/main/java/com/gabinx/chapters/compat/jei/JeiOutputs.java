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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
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

//? if <26 {
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
//?} else {
/*import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import org.jetbrains.annotations.Nullable;
*///?}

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
    //? if <26 {
    private final RegistryAccess registries;
    //?}
    private final RecipeHash hash;
    private final Map<RecipeType<?>, Map<Object, List<Lock>>> built = new HashMap<>();
    private boolean firstPass = true;
    private boolean warned;

    //? if <26 {
    private boolean canAskForOneRole = true;

    JeiOutputs(IJeiRuntime jei, Map<ContentKind, JeiContent<?>> contents, RegistryAccess registries, RecipeHash hash) {
    //?} else {
    /*JeiOutputs(IJeiRuntime jei, Map<ContentKind, JeiContent<?>> contents, RecipeHash hash) {
    *///?}
        this.manager = jei.getRecipeManager();
        this.contents = contents;
        //? if <26 {
        this.registries = registries;
        //?}
        this.hash = hash;
    }

    private static boolean canListIngredients() {
        try {
            //? if <26 {
            IRecipeManager.class.getMethod("getRecipeIngredients", IRecipeCategory.class, Object.class, Set.class);
            //?} else {
            /*IRecipeManager.class.getMethod("getRecipeIngredients", IRecipeCategory.class, Object.class);
            *///?}
            return true;
        } catch (NoSuchMethodException | LinkageError e) {
            return false;
        }
    }

    List<Lock> of(RecipeType<?> type, Object recipe) {
        if (recipe instanceof RecipeHolder<?> holder
                && ONE_RESULT.contains(holder.value().getClass())
                && type.getUid().getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)) {
            //? if <26 {
            ItemStack result = holder.value().getResultItem(registries);
            return result.isEmpty() ? List.of() : List.of(new Lock(ContentKind.ITEM, BuiltInRegistries.ITEM.getKey(result.getItem())));
            //?} else {
            /*List<Lock> result = shownResult(holder.value());
            if (result != null) {
                return result;
            }
            *///?}
        }
        return built.computeIfAbsent(type, key -> new IdentityHashMap<>())
                .computeIfAbsent(recipe, key -> knownOrFromLayout(type, recipe));
    //? if >=26 {
    /*}

    /^* {@code null} when the recipe does not simply show one item. ^/
    @Nullable
    private static List<Lock> shownResult(Recipe<?> recipe) {
        List<RecipeDisplay> displays = recipe.display();
        return displays.size() == 1 && displays.getFirst().result() instanceof SlotDisplay.ItemStackSlotDisplay(ItemStackTemplate result)
                ? List.of(new Lock(ContentKind.ITEM, BuiltInRegistries.ITEM.getKey(result.item().value())))
                : null;
    *///?}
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
        //? if <26 {
        Name name = new Name(type.getUid(), ((RecipeHolder<?>) recipe).id());
        //?} else {
        /*Name name = new Name(type.getUid(), ((RecipeHolder<?>) recipe).id().identifier());
        *///?}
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
        //? if <26 {
        if (canAskForOneRole) {
            try {
                return manager.getRecipeIngredients(
                        manager.getRecipeCategory(type), (T) recipe, Set.of(RecipeIngredientRole.OUTPUT));
            } catch (NoSuchMethodError e) {
                // JEI has it since 19.69.
                canAskForOneRole = false;
            }
        }
        //?}
        return manager.getRecipeIngredients(manager.getRecipeCategory(type), (T) recipe);
    }
}
