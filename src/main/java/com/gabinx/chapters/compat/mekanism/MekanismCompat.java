package com.gabinx.chapters.compat.mekanism;

import com.gabinx.chapters.event.LoadingProblems;
import com.gabinx.chapters.event.MachineResults;
import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.hook.InstalledMods;
import com.gabinx.chapters.logic.ChemicalCatalog;
import com.gabinx.chapters.stage.CoveredRecipeTypes;
import com.gabinx.chapters.stage.GenericGate;
import com.gabinx.chapters.stage.MachineOwners;
import com.gabinx.chapters.stage.RegistryContentCatalog;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Set;

/**
 * Gives the core Mekanism's chemicals, and tells it which blocks of Mekanism are machines. {@link MekanismChemicalIndex}
 * and {@link MekanismOwners} only load when Mekanism is there.
 */
public final class MekanismCompat {
    /**
     * Every recipe type of a machine. {@code energy_conversion} and {@code chemical_conversion} are missing: they turn an
     * item in a slot into energy or a chemical, for any machine, without a recipe that is taken up.
     */
    private static final List<String> MACHINE_RECIPES = List.of(
            "activating", "centrifuging", "chemical_infusing", "combining", "compressing", "crushing", "crystallizing",
            "dissolution", "enriching", "evaporating", "injecting", "metallurgic_infusing", "nucleosynthesizing", "oxidizing",
            "painting", "pigment_extracting", "pigment_mixing", "purifying", "reaction", "rotary", "sawing", "separating",
            "smelting", "washing");

    private MekanismCompat() {
    }

    public static void bootstrap() {
        if (!InstalledMods.isUsable("mekanism")) {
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
        // A lambda, not a method reference: that would load the class here.
        LoadingProblems.connect("Mekanism (owners of its machines)", () -> {
            MachineOwners.track(block -> MekanismOwners.isMachine(block));
            GenericGate.leaveTo("mekanism");
        });
        LoadingProblems.connect("Mekanism (results of its machines)", () -> MachineResults.track(slot -> MekanismOwners.isResult(slot)));
    }

    /** Once it is known whether the machines ask. */
    public static void declareCovered() {
        if (InstalledMods.isUsable("mekanism") && HookCheck.areInPlace("RecipeCacheLookupMonitorMixin", "CachedRecipeMixin")) {
            CoveredRecipeTypes.add(MACHINE_RECIPES.stream()
                    .map(type -> ResourceLocation.fromNamespaceAndPath("mekanism", type))
                    .toList());
        }
    }
}
