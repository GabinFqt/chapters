package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.ItemVariant;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The kinds of content that JEI lists. A kind that this JEI does not know is left out. So are chemicals, while Mekanism
 * has no version for Minecraft 26.
 */
final class JeiContents {
    private JeiContents() {
    }

    static Map<ContentKind, JeiContent<?>> of(IJeiRuntime jei) {
        Map<ContentKind, JeiContent<?>> contents = new LinkedHashMap<>();
        contents.put(ContentKind.ITEM, new JeiContent<>(jei, ContentKind.ITEM, new Items()));
        jei.getIngredientManager().getIngredientTypeChecked(FluidStack.class)
                .ifPresent(type -> contents.put(ContentKind.FLUID, new JeiContent<>(jei, ContentKind.FLUID, new FluidStacks(type))));
        return contents;
    }

    private static final class Items implements JeiContent.Stacks<ItemStack> {
        @Override
        public IIngredientType<ItemStack> type() {
            return VanillaTypes.ITEM_STACK;
        }

        @Override
        @Nullable
        public Identifier idOf(ItemStack stack) {
            return stack.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(stack.getItem());
        }

        @Override
        @Nullable
        public ItemStack plain(Identifier id) {
            ItemStack plain = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
            return plain.isEmpty() ? null : plain;
        }

        @Override
        public boolean standsFor(ItemStack listed, ItemStack plain) {
            return ItemStack.isSameItemSameComponents(listed, plain);
        }

        @Override
        public boolean isVariantLocked(ClientStageView.Hidden locks, Identifier id, ItemStack stack) {
            return locks.hidesVariant(id, stack);
        }

        @Override
        public boolean matches(ItemVariant variant, ItemStack stack) {
            return variant.matches().test(stack);
        }
    }

    private record FluidStacks(IIngredientType<FluidStack> type) implements JeiContent.Stacks<FluidStack> {
        @Override
        @Nullable
        public Identifier idOf(FluidStack stack) {
            return stack.isEmpty() ? null : BuiltInRegistries.FLUID.getKey(stack.getFluid());
        }

        @Override
        @Nullable
        public FluidStack plain(Identifier id) {
            Fluid fluid = BuiltInRegistries.FLUID.getValue(id);
            return fluid == Fluids.EMPTY ? null : new FluidStack(fluid, 1000);
        }

        @Override
        public boolean standsFor(FluidStack listed, FluidStack plain) {
            return true;
        }
    }
}
