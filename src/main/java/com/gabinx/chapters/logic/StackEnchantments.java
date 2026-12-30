package com.gabinx.chapters.logic;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** The enchantments that a stack carries: those that work, and those that a book keeps for an anvil. */
public final class StackEnchantments {
    private StackEnchantments() {
    }

    /** The first one that passes the test, or {@code null}. Two map lookups for a stack without any. */
    @Nullable
    public static ResourceLocation first(ItemStack stack, Predicate<ResourceLocation> test) {
        return first(stack.getComponents(), test);
    }

    /** Same for components that are on no stack, such as those that every stack of an item starts with. */
    @Nullable
    static ResourceLocation first(DataComponentMap components, Predicate<ResourceLocation> test) {
        ResourceLocation onItem = first(components, DataComponents.ENCHANTMENTS, test);
        return onItem != null ? onItem : first(components, DataComponents.STORED_ENCHANTMENTS, test);
    }

    @Nullable
    private static ResourceLocation first(
            DataComponentMap components, DataComponentType<ItemEnchantments> component, Predicate<ResourceLocation> test) {
        ItemEnchantments enchantments = components.get(component);
        if (enchantments == null || enchantments.isEmpty()) {
            return null;
        }
        for (Holder<Enchantment> enchantment : enchantments.keySet()) {
            ResourceLocation id = idOf(enchantment);
            if (id != null && test.test(id)) {
                return id;
            }
        }
        return null;
    }

    public static List<ResourceLocation> all(ItemStack stack) {
        List<ResourceLocation> all = new ArrayList<>();
        first(stack, id -> {
            if (!all.contains(id)) {
                all.add(id);
            }
            return false;
        });
        return all;
    }

    /** {@code null} for one that is in no registry, which no lock can name. */
    @Nullable
    public static ResourceLocation idOf(Holder<Enchantment> enchantment) {
        ResourceKey<Enchantment> key = enchantment.getKey();
        //? if <26 {
        return key == null ? null : key.location();
        //?} else {
        /*return key == null ? null : key.identifier();
        *///?}
    }
}
