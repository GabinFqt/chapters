package com.gabinx.chapters.compat.mekanism;

import mekanism.api.MekanismAPI;
import mekanism.api.chemical.Chemical;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The chemicals that Mekanism has registered. Not built and not plugged in while Mekanism has no version for Minecraft 26.
 */
@SuppressWarnings("removal")
public final class MekanismChemicalIndex {
    private MekanismChemicalIndex() {
    }

    public static Set<Identifier> chemicalsInTag(Identifier tagId) {
        Set<Identifier> out = new LinkedHashSet<>();
        var registry = MekanismAPI.CHEMICAL_REGISTRY;
        TagKey<Chemical> tag = TagKey.create(registry.key(), tagId);
        registry.getTag(tag).ifPresent(holders -> {
            for (Holder<Chemical> holder : holders) {
                Identifier key = registry.getKey(holder.value());
                if (key != null && !MekanismAPI.EMPTY_CHEMICAL_NAME.equals(key)) {
                    out.add(key);
                }
            }
        });
        return out;
    }

    public static Set<Identifier> chemicalsInNamespace(String namespace) {
        Set<Identifier> out = new LinkedHashSet<>();
        var registry = MekanismAPI.CHEMICAL_REGISTRY;
        for (Chemical chemical : registry) {
            if (chemical == null) {
                continue;
            }
            Identifier key = registry.getKey(chemical);
            if (key != null
                    && !MekanismAPI.EMPTY_CHEMICAL_NAME.equals(key)
                    && namespace.equals(key.getNamespace())) {
                out.add(key);
            }
        }
        return out;
    }
}
