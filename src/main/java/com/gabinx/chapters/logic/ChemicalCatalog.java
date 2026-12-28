package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.Set;

/** The chemicals of the mod that adds them. {@link #NONE} until that mod's compat class puts its own in place. */
public interface ChemicalCatalog {
    ChemicalCatalog NONE = new ChemicalCatalog() {
        @Override
        public Set<ResourceLocation> inTag(ResourceLocation tagId) {
            return Set.of();
        }

        @Override
        public Set<ResourceLocation> inNamespace(String namespace) {
            return Set.of();
        }
    };

    Set<ResourceLocation> inTag(ResourceLocation tagId);

    Set<ResourceLocation> inNamespace(String namespace);
}
