package com.gabinx.chapters.compat.immersiveengineering;

import com.gabinx.chapters.api.MachineGate;
import com.gabinx.chapters.event.LoadingProblems;
import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.hook.InstalledMods;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;

/** Connects Immersive Engineering. {@link ImmersiveMachines} only loads when that mod is there. */
public final class ImmersiveCompat {
    private static final String MOD = "immersiveengineering";

    private ImmersiveCompat() {
    }

    public static void bootstrap() {
        if (InstalledMods.isUsable(MOD)) {
            // Lambdas, not method references: those would load the class here, outside the catch.
            LoadingProblems.connect("Immersive Engineering (owners of its machines)", () -> {
                MachineGate.trackStructures(block -> ImmersiveMachines.wholeOf(block));
                ImmersiveMachines.listen(NeoForge.EVENT_BUS, EventPriority.LOWEST);
            });
        }
    }

    /** Not {@code blueprint}: players use those recipes in the Engineer's Workbench too, which does not ask. */
    public static void declareCovered() {
        if (!InstalledMods.isUsable(MOD)) {
            return;
        }
        covers("MultiblockProcessorMixin", List.of(
                "crusher", "metal_press", "arc_furnace", "mixer", "squeezer", "fermenter", "refinery", "bottling_machine"));
        covers("CachedRecipeListMixin", List.of("coke_oven", "alloy", "blast_furnace", "sawmill", "cloche"));
    }

    private static void covers(String mixin, List<String> recipeTypes) {
        if (HookCheck.areInPlace(mixin)) {
            MachineGate.coversRecipeTypes(recipeTypes.stream()
                    .map(type -> ResourceLocation.fromNamespaceAndPath(MOD, type))
                    .toArray(ResourceLocation[]::new));
        }
    }
}
