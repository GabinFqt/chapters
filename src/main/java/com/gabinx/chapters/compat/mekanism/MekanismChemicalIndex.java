package com.gabinx.chapters.compat.mekanism;

import mekanism.api.MekanismAPI;
import mekanism.api.chemical.Chemical;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The chemicals that Mekanism has registered. Loaded only with Mekanism; the core asks through {@link MekanismCompat}.
 */
@SuppressWarnings("removal")
public final class MekanismChemicalIndex {
    private MekanismChemicalIndex() {
    }

    /** Key of a chemical stack in EMI. */
    public static boolean isChemical(Object key) {
        return key instanceof Chemical;
    }

    public static Set<ResourceLocation> chemicalsInTag(ResourceLocation tagId) {
        Set<ResourceLocation> out = new LinkedHashSet<>();
        var registry = MekanismAPI.CHEMICAL_REGISTRY;
        TagKey<Chemical> tag = TagKey.create(registry.key(), tagId);
        registry.getTag(tag).ifPresent(holders -> {
            for (Holder<Chemical> holder : holders) {
                ResourceLocation key = registry.getKey(holder.value());
                if (key != null && !MekanismAPI.EMPTY_CHEMICAL_NAME.equals(key)) {
                    out.add(key);
                }
            }
        });
        return out;
    }

    public static Set<ResourceLocation> chemicalsInNamespace(String namespace) {
        Set<ResourceLocation> out = new LinkedHashSet<>();
        var registry = MekanismAPI.CHEMICAL_REGISTRY;
        for (Chemical chemical : registry) {
            if (chemical == null) {
                continue;
            }
            ResourceLocation key = registry.getKey(chemical);
            if (key != null
                    && !MekanismAPI.EMPTY_CHEMICAL_NAME.equals(key)
                    && namespace.equals(key.getNamespace())) {
                out.add(key);
            }
        }
        return out;
    }
}
