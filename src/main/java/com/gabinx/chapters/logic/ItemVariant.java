package com.gabinx.chapters.logic;

import com.mojang.serialization.DataResult;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/** A {@link VariantLock} that can look at a stack: its components are read with the registries of one server. */
public record ItemVariant(VariantLock lock, Predicate<ItemStack> matches) {
    /** The cheap questions first: most players of most packs have the stage. */
    public boolean isRestricted(ItemStack stack, Set<Identifier> owned, Restriction restriction) {
        return lock.flags().allows(restriction)
                && LockRules.isLocked(lock.stages(), owned)
                && matches.test(stack);
    }

    /** Leaves out what {@code reader} cannot read: the server lists it among the mistakes of the stage. */
    public static List<ItemVariant> read(
            List<VariantLock> locks, Function<String, DataResult<Predicate<ItemStack>>> reader) {
        List<ItemVariant> variants = new ArrayList<>(locks.size());
        for (VariantLock lock : locks) {
            reader.apply(lock.components()).result().ifPresent(matches -> variants.add(new ItemVariant(lock, matches)));
        }
        return List.copyOf(variants);
    }

    public static Map<Identifier, List<ItemVariant>> readAll(
            Map<Identifier, List<VariantLock>> locks, Function<String, DataResult<Predicate<ItemStack>>> reader) {
        Map<Identifier, List<ItemVariant>> variants = new LinkedHashMap<>();
        locks.forEach((item, all) -> variants.put(item, read(all, reader)));
        return variants;
    }

    /** By what is locked: a predicate read twice is another object. */
    @Override
    public boolean equals(Object other) {
        return other instanceof ItemVariant variant && lock.equals(variant.lock);
    }

    @Override
    public int hashCode() {
        return lock.hashCode();
    }
}
