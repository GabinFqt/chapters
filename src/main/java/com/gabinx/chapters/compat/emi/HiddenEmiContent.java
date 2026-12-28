package com.gabinx.chapters.compat.emi;

import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * What EMI must not show for one set of stages. Immutable, so EMI's own threads can read it while the client
 * thread prepares the next one. Every question is a hash lookup per stack.
 */
final class HiddenEmiContent {
    static final HiddenEmiContent NONE = new HiddenEmiContent(ClientStageView.Hidden.NOTHING, key -> false);

    private final ClientStageView.Hidden ids;
    private final Predicate<Object> isChemical;

    /** {@code isChemical} recognises the key of a Mekanism chemical stack, without naming a Mekanism class here. */
    HiddenEmiContent(ClientStageView.Hidden ids, Predicate<Object> isChemical) {
        this.ids = ids;
        this.isChemical = isChemical;
    }

    boolean sameIds(ClientStageView.Hidden other) {
        return ids.equals(other);
    }

    boolean hides(EmiStack stack) {
        // The key tells the kind of content: an item and its fluid can share one id.
        Object key = stack.getKey();
        if (key instanceof Item) {
            return contains(ids.of(ContentKind.ITEM), stack)
                    || !ids.variants().isEmpty() && ids.hidesVariant(stack.getId(), stack.getItemStack());
        }
        if (key instanceof Fluid) {
            return contains(ids.of(ContentKind.FLUID), stack);
        }
        Set<ResourceLocation> chemicals = ids.of(ContentKind.CHEMICAL);
        return !chemicals.isEmpty() && isChemical.test(key) && contains(chemicals, stack);
    }

    private static boolean contains(Set<ResourceLocation> hidden, EmiStack stack) {
        return !hidden.isEmpty() && hidden.contains(stack.getId());
    }

    /** True when nothing of the ingredient is left to show. A tag with one free item stays. */
    boolean hides(EmiIngredient ingredient) {
        for (EmiStack stack : ingredient.getEmiStacks()) {
            if (!hides(stack)) {
                return false;
            }
        }
        return true;
    }

    boolean hides(EmiRecipe recipe) {
        for (EmiStack output : recipe.getOutputs()) {
            if (hides(output)) {
                return true;
            }
        }
        return !ids.of(ContentKind.RECIPE).isEmpty() && hasHiddenId(recipe);
    }

    private boolean hasHiddenId(EmiRecipe recipe) {
        ResourceLocation id = recipe.getId();
        if (id != null && ids.of(ContentKind.RECIPE).contains(id)) {
            return true;
        }
        // Recipes that come from a JEI plugin, and some mod plugins, show a made-up id. The real one is on the recipe.
        RecipeHolder<?> backing = recipe.getBackingRecipe();
        return backing != null && ids.of(ContentKind.RECIPE).contains(backing.id());
    }

    List<EmiStack> visibleStacks(List<EmiStack> all) {
        return without(all, this::hides);
    }

    List<EmiRecipe> visibleRecipes(List<EmiRecipe> all) {
        return without(all, this::hides);
    }

    List<EmiIngredient> visibleIngredients(List<EmiIngredient> all) {
        return without(all, this::hides);
    }

    /** The same list when nothing in it is hidden, so the usual case copies nothing. */
    private static <T> List<T> without(List<T> all, Predicate<T> hidden) {
        List<T> kept = null;
        int seen = 0;
        for (T entry : all) {
            boolean hide = hidden.test(entry);
            if (hide && kept == null) {
                kept = new ArrayList<>(all.size());
                kept.addAll(all.subList(0, seen));
            } else if (!hide && kept != null) {
                kept.add(entry);
            }
            seen++;
        }
        return kept == null ? all : Collections.unmodifiableList(kept);
    }
}
