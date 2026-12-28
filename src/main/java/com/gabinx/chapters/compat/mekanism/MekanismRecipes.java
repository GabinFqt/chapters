package com.gabinx.chapters.compat.mekanism;

import com.gabinx.chapters.compat.MachineRecipe;
import com.gabinx.chapters.compat.RecipeIds;
import com.gabinx.chapters.stage.ServerState;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.recipes.ChemicalChemicalToChemicalRecipe;
import mekanism.api.recipes.ChemicalCrystallizerRecipe;
import mekanism.api.recipes.ChemicalToChemicalRecipe;
import mekanism.api.recipes.CombinerRecipe;
import mekanism.api.recipes.ElectrolysisRecipe;
import mekanism.api.recipes.FluidChemicalToChemicalRecipe;
import mekanism.api.recipes.FluidToFluidRecipe;
import mekanism.api.recipes.ItemStackChemicalToObjectRecipe;
import mekanism.api.recipes.ItemStackToChemicalRecipe;
import mekanism.api.recipes.ItemStackToFluidOptionalItemRecipe;
import mekanism.api.recipes.ItemStackToFluidRecipe;
import mekanism.api.recipes.ItemStackToItemStackRecipe;
import mekanism.api.recipes.MekanismRecipe;
import mekanism.api.recipes.PressurizedReactionRecipe;
import mekanism.api.recipes.RotaryRecipe;
import mekanism.api.recipes.SawmillRecipe;
import mekanism.common.recipe.MekanismRecipeType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The id and the outputs of a Mekanism recipe. Its machines only hold the recipe, and each family tells its outputs its own way. */
final class MekanismRecipes {
    /** What Mekanism puts before the id of a furnace recipe when it makes its own copy for the Energized Smelter. */
    private static final String COPIED = "/mekanism_generated/";

    private static final ServerState.Part<RecipeIds> SMELTING = ServerState.part(RecipeIds::new);

    private MekanismRecipes() {
    }

    static MachineRecipe describe(ServerLevel level, MekanismRecipe<?> recipe) {
        Outputs outputs = new Outputs();
        outputs.readFrom(recipe);
        return new MachineRecipe(idOf(level, recipe), outputs.items, outputs.fluids, outputs.chemicals);
    }

    @Nullable
    private static ResourceLocation idOf(ServerLevel level, MekanismRecipe<?> recipe) {
        ResourceLocation id = RecipeIds.of(level.getServer(), recipe);
        if (id != null || recipe.getType() != MekanismRecipeType.SMELTING.get()) {
            return id;
        }
        ResourceLocation copy = SMELTING.get().find(MekanismRecipeType.SMELTING.getRecipes(level), recipe);
        return copy != null && copy.getPath().startsWith(COPIED)
                ? copy.withPath(copy.getPath().substring(COPIED.length()))
                : copy;
    }

    private static final class Outputs {
        private final List<ItemStack> items = new ArrayList<>();
        private final List<FluidStack> fluids = new ArrayList<>();
        private final List<ResourceLocation> chemicals = new ArrayList<>();

        private void readFrom(MekanismRecipe<?> recipe) {
            switch (recipe) {
                case ItemStackToItemStackRecipe made -> made.getOutputDefinition().forEach(this::add);
                case ItemStackChemicalToObjectRecipe<?> made -> made.getOutputDefinition().forEach(this::add);
                case CombinerRecipe made -> made.getOutputDefinition().forEach(this::add);
                case ChemicalCrystallizerRecipe made -> made.getOutputDefinition().forEach(this::add);
                case SawmillRecipe made -> {
                    made.getMainOutputDefinition().forEach(this::add);
                    made.getSecondaryOutputDefinition().forEach(this::add);
                }
                case ChemicalToChemicalRecipe made -> made.getOutputDefinition().forEach(this::add);
                case ChemicalChemicalToChemicalRecipe made -> made.getOutputDefinition().forEach(this::add);
                case FluidChemicalToChemicalRecipe made -> made.getOutputDefinition().forEach(this::add);
                case ItemStackToChemicalRecipe made -> made.getOutputDefinition().forEach(this::add);
                case ElectrolysisRecipe made -> made.getOutputDefinition().forEach(gases -> {
                    add(gases.left());
                    add(gases.right());
                });
                case FluidToFluidRecipe made -> made.getOutputDefinition().forEach(this::add);
                case ItemStackToFluidRecipe made -> made.getOutputDefinition().forEach(this::add);
                case ItemStackToFluidOptionalItemRecipe made -> made.getOutputDefinition().forEach(both -> {
                    add(both.fluid());
                    add(both.optionalItem());
                });
                case PressurizedReactionRecipe made -> made.getOutputDefinition().forEach(both -> {
                    add(both.item());
                    add(both.chemical());
                });
                // One recipe for both ways of the Rotary Condensentrator: a lock on either side stops it.
                case RotaryRecipe made -> {
                    if (made.hasFluidToChemical()) {
                        made.getChemicalOutputDefinition().forEach(this::add);
                    }
                    if (made.hasChemicalToFluid()) {
                        made.getFluidOutputDefinition().forEach(this::add);
                    }
                }
                // Another mod's own family: its id still counts.
                default -> { }
            }
        }

        private void add(Object output) {
            if (output instanceof ItemStack item && !item.isEmpty()) {
                items.add(item);
            } else if (output instanceof FluidStack fluid && !fluid.isEmpty()) {
                fluids.add(fluid);
            } else if (output instanceof ChemicalStack chemical && !chemical.isEmpty()) {
                chemical.getChemicalHolder().unwrapKey().ifPresent(key -> chemicals.add(key.location()));
            }
        }
    }
}
