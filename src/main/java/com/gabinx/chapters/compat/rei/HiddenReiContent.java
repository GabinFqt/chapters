package com.gabinx.chapters.compat.rei;

import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import dev.architectury.fluid.FluidStack;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.Optional;
import java.util.Set;

/**
 * What REI must not show for one set of stages. Immutable, because REI asks from its own threads too. Every question is a
 * hash lookup per stack. Mekanism gives REI no chemicals, so there are none here.
 */
record HiddenReiContent(ClientStageView.Hidden ids) {
    static final HiddenReiContent NONE = new HiddenReiContent(ClientStageView.Hidden.NOTHING);

    boolean hides(EntryStack<?> stack) {
        Object value = stack.getValue();
        if (value instanceof ItemStack item) {
            return ids.hides(item);
        }
        Set<ResourceLocation> fluids = ids.of(ContentKind.FLUID);
        return !fluids.isEmpty() && value instanceof FluidStack fluid
                && fluids.contains(BuiltInRegistries.FLUID.getKey(fluid.getFluid()));
    }

    /** By any output, or by its own id. */
    boolean hides(Display display) {
        for (EntryIngredient output : display.getOutputEntries()) {
            for (EntryStack<?> stack : output) {
                if (hides(stack)) {
                    return true;
                }
            }
        }
        return !ids.of(ContentKind.RECIPE).isEmpty() && hasHiddenId(display);
    }

    private boolean hasHiddenId(Display display) {
        Optional<ResourceLocation> location = display.getDisplayLocation();
        if (location.isPresent() && ids.of(ContentKind.RECIPE).contains(location.get())) {
            return true;
        }
        // The plugin of a mod may leave the id out, or make one up. REI knows the recipe it was made from.
        return DisplayRegistry.getInstance().getDisplayOrigin(display) instanceof RecipeHolder<?> recipe
                && ids.of(ContentKind.RECIPE).contains(recipe.id());
    }
}
