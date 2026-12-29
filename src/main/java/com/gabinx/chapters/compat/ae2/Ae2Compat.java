package com.gabinx.chapters.compat.ae2;

import com.gabinx.chapters.event.LoadingProblems;
import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.hook.InstalledMods;
import com.gabinx.chapters.stage.CoveredRecipeTypes;
import com.gabinx.chapters.stage.MachineOwners;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;

/**
 * Tells the core which blocks of AE2 are machines. {@link Ae2Machines} and {@link Ae2Crafts} only load when AE2 is there.
 */
public final class Ae2Compat {
    private Ae2Compat() {
    }

    public static void bootstrap() {
        if (InstalledMods.isUsable("ae2")) {
            // Lambdas, not method references: those would load the class here, outside the catch.
            LoadingProblems.connect("AE2 (owners of its machines)", () -> {
                MachineOwners.track(block -> Ae2Machines.isMachine(block));
                NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> Ae2Crafts.onServerTick());
            });
        }
    }

    /** Once it is known whether the Inscriber asks. */
    public static void declareCovered() {
        if (InstalledMods.isUsable("ae2") && HookCheck.areInPlace("InscriberBlockEntityMixin")) {
            CoveredRecipeTypes.add(List.of(ResourceLocation.fromNamespaceAndPath("ae2", "inscriber")));
        }
    }
}
