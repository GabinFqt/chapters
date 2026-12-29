package com.gabinx.chapters.compat.ae2;

import com.gabinx.chapters.api.ChaptersExtensions;
import com.gabinx.chapters.api.extension.StageEffects;
import com.gabinx.chapters.event.LoadingProblems;
import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.hook.InstalledMods;
import com.gabinx.chapters.stage.CoveredRecipeTypes;
import com.gabinx.chapters.stage.MachineOwners;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** Tells the core that the Inscriber is a machine. {@link Ae2Machines} only loads when AE2 is there. */
public final class Ae2Compat {
    private Ae2Compat() {
    }

    public static void bootstrap() {
        if (InstalledMods.isUsable("ae2")) {
            // Lambdas, not method references: those would load the class here, outside the catch.
            LoadingProblems.connect("AE2 (owners of its Inscribers)", () -> {
                MachineOwners.track(block -> Ae2Machines.isInscriber(block));
                ChaptersExtensions.registerEffects(new StageEffects() {
                    @Override
                    public void sendStages(ServerPlayer player) {
                        Ae2Machines.wakeRefused();
                    }

                    @Override
                    public void sendStageChange(ServerPlayer player, ResourceLocation stage, boolean added) {
                        Ae2Machines.wakeRefused();
                    }

                    @Override
                    public void broadcastLocks() {
                        Ae2Machines.wakeRefused();
                    }
                });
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
