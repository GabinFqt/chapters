package com.gabinx.chapters.compat.mekanism;

import mekanism.api.MekanismAPI;
import mekanism.api.chemical.ChemicalStack;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Mekanism's chemicals as JEI ingredients. The JEI plugin also loads without Mekanism, so it only sees plain objects,
 * and calls this class only when Mekanism is there. Everything here is in the two APIs: no class or method is looked
 * up by name, so a change in Mekanism fails the build.
 */
@SuppressWarnings({"removal", "unchecked"})
public final class MekanismJeiChemicals {
    private MekanismJeiChemicals() {
    }

    /** Empty when Mekanism's own JEI plugin registered no chemicals. */
    public static Optional<IIngredientType<Object>> ingredientType(IIngredientManager ingredients) {
        return ingredients.getIngredientTypeChecked(ChemicalStack.class).map(type -> (IIngredientType<Object>) (IIngredientType<?>) type);
    }

    @Nullable
    public static ResourceLocation idOf(Object ingredient) {
        return ingredient instanceof ChemicalStack stack && !stack.isEmpty()
                ? MekanismAPI.CHEMICAL_REGISTRY.getKey(stack.getChemical())
                : null;
    }

    /** A stage may list a chemical that is not installed: {@code null}, there is nothing to hide. */
    @Nullable
    public static Object stackOf(ResourceLocation chemicalId) {
        return MekanismAPI.CHEMICAL_REGISTRY.containsKey(chemicalId)
                ? new ChemicalStack(MekanismAPI.CHEMICAL_REGISTRY.get(chemicalId), 1L)
                : null;
    }
}
