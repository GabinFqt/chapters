package com.gabinx.chapters.logic;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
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
    public static Identifier first(ItemStack stack, Predicate<Identifier> test) {
        Identifier onItem = first(stack, DataComponents.ENCHANTMENTS, test);
        return onItem != null ? onItem : first(stack, DataComponents.STORED_ENCHANTMENTS, test);
    }

    @Nullable
    private static Identifier first(
            ItemStack stack, DataComponentType<ItemEnchantments> component, Predicate<Identifier> test) {
        ItemEnchantments enchantments = stack.get(component);
        if (enchantments == null || enchantments.isEmpty()) {
            return null;
        }
        for (Holder<Enchantment> enchantment : enchantments.keySet()) {
            Identifier id = idOf(enchantment);
            if (id != null && test.test(id)) {
                return id;
            }
        }
        return null;
    }

    public static List<Identifier> all(ItemStack stack) {
        List<Identifier> all = new ArrayList<>();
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
    public static Identifier idOf(Holder<Enchantment> enchantment) {
        ResourceKey<Enchantment> key = enchantment.getKey();
        return key == null ? null : key.identifier();
    }
}
