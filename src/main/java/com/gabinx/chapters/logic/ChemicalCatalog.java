package com.gabinx.chapters.logic;

import net.minecraft.resources.Identifier;

import java.util.Set;

/**
 * The chemicals of the mod that adds them. {@link #NONE} until that mod's compat class puts its own in place: always,
 * while Mekanism has no version for Minecraft 26.
 */
public interface ChemicalCatalog {
    ChemicalCatalog NONE = new ChemicalCatalog() {
        @Override
        public Set<Identifier> inTag(Identifier tagId) {
            return Set.of();
        }

        @Override
        public Set<Identifier> inNamespace(String namespace) {
            return Set.of();
        }
    };

    Set<Identifier> inTag(Identifier tagId);

    Set<Identifier> inNamespace(String namespace);
}
