package com.gabinx.chapters.compat.mekanism;

import com.gabinx.chapters.logic.ChemicalCatalog;
import com.gabinx.chapters.stage.RegistryContentCatalog;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

import java.util.Set;

/** Gives the core Mekanism's chemicals. {@link MekanismChemicalIndex} only loads when Mekanism is there. */
public final class MekanismCompat {
    private MekanismCompat() {
    }

    public static void bootstrap() {
        if (!ModList.get().isLoaded("mekanism")) {
            return;
        }
        RegistryContentCatalog.INSTANCE.useChemicals(new ChemicalCatalog() {
            @Override
            public Set<ResourceLocation> inTag(ResourceLocation tagId) {
                return MekanismChemicalIndex.chemicalsInTag(tagId);
            }

            @Override
            public Set<ResourceLocation> inNamespace(String namespace) {
                return MekanismChemicalIndex.chemicalsInNamespace(namespace);
            }
        });
    }
}
