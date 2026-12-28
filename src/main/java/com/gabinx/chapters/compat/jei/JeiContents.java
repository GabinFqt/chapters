package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.compat.mekanism.MekanismJeiChemicals;
import com.gabinx.chapters.logic.ContentKind;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** The kinds of content that JEI lists. A kind that this JEI does not know is left out. */
final class JeiContents {
    private JeiContents() {
    }

    static Map<ContentKind, JeiContent<?>> of(IJeiRuntime jei) {
        Map<ContentKind, JeiContent<?>> contents = new EnumMap<>(ContentKind.class);
        contents.put(ContentKind.ITEM, new JeiContent<>(jei, new Items()));
        jei.getIngredientManager().getIngredientTypeChecked(FluidStack.class)
                .ifPresent(type -> contents.put(ContentKind.FLUID, new JeiContent<>(jei, new FluidStacks(type))));
        if (ModList.get().isLoaded("mekanism")) {
            MekanismJeiChemicals.ingredientType(jei.getIngredientManager()).ifPresentOrElse(
                    type -> contents.put(ContentKind.CHEMICAL, new JeiContent<>(jei, new ChemicalStacks(type))),
                    () -> Chapters.LOGGER.warn(
                            "Mekanism lists no chemicals in JEI. Locked chemicals cannot be hidden there."));
        }
        return contents;
    }

    private static final class Items implements JeiContent.Stacks<ItemStack> {
        @Override
        public IIngredientType<ItemStack> type() {
            return VanillaTypes.ITEM_STACK;
        }

        @Override
        @Nullable
        public ResourceLocation idOf(ItemStack stack) {
            return stack.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(stack.getItem());
        }

        @Override
        @Nullable
        public ItemStack plain(ResourceLocation id) {
            ItemStack plain = new ItemStack(BuiltInRegistries.ITEM.get(id));
            return plain.isEmpty() ? null : plain;
        }

        @Override
        public boolean standsFor(ItemStack listed, ItemStack plain) {
            return ItemStack.isSameItemSameComponents(listed, plain);
        }
    }

    private record FluidStacks(IIngredientType<FluidStack> type) implements JeiContent.Stacks<FluidStack> {
        @Override
        @Nullable
        public ResourceLocation idOf(FluidStack stack) {
            return stack.isEmpty() ? null : BuiltInRegistries.FLUID.getKey(stack.getFluid());
        }

        @Override
        @Nullable
        public FluidStack plain(ResourceLocation id) {
            Fluid fluid = BuiltInRegistries.FLUID.get(id);
            return fluid == Fluids.EMPTY ? null : new FluidStack(fluid, 1000);
        }

        @Override
        public boolean standsFor(FluidStack listed, FluidStack plain) {
            return true;
        }
    }

    /** Plain objects, because this class also loads without Mekanism. */
    private record ChemicalStacks(IIngredientType<Object> type) implements JeiContent.Stacks<Object> {
        @Override
        @Nullable
        public ResourceLocation idOf(Object stack) {
            return MekanismJeiChemicals.idOf(stack);
        }

        @Override
        @Nullable
        public Object plain(ResourceLocation id) {
            return MekanismJeiChemicals.stackOf(id);
        }

        @Override
        public boolean standsFor(Object listed, Object plain) {
            return true;
        }
    }
}
