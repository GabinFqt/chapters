package com.gabinx.chapters.compat.create;

import com.gabinx.chapters.event.LoadingProblems;
import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.hook.InstalledMods;
import com.gabinx.chapters.stage.CoveredRecipeTypes;
import com.gabinx.chapters.stage.GenericGate;
import com.gabinx.chapters.stage.MachineOwners;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Tells the core which blocks of Create are machines. {@link CreateMachines} only loads when Create is there. */
public final class CreateCompat {
    private CreateCompat() {
    }

    public static void bootstrap() {
        if (InstalledMods.isUsable("create")) {
            // A lambda, not a method reference: that would load the class here, outside the catch.
            LoadingProblems.connect("Create (owners of its machines)", () -> {
                MachineOwners.track(block -> CreateMachines.isMachine(block));
                // Some of its blocks look recipes up for others, such as the one between two Crushing Wheels.
                GenericGate.leaveTo("create");
            });
        }
    }

    /** Once it is known which machines ask. {@code create:conversion} has no machine, so it is never declared. */
    public static void declareCovered() {
        if (!InstalledMods.isUsable("create")) {
            return;
        }
        covers(List.of("basin", "mixing", "compacting"), "BasinOperatingBlockEntityMixin");
        covers(List.of("pressing"), "MechanicalPressBlockEntityMixin");
        covers(List.of("deploying"), "DeployerBlockEntityMixin");
        covers(List.of("item_application"), "DeployerBlockEntityMixin", "ManualApplicationRecipeMixin");
        covers(List.of("sandpaper_polishing"), "DeployerBlockEntityMixin", "SandPaperItemMixin");
        covers(List.of("crushing"), "CrushingWheelControllerBlockEntityMixin");
        // The wheels crush what only has a milling recipe.
        covers(List.of("milling"), "MillstoneBlockEntityMixin", "CrushingWheelControllerBlockEntityMixin");
        covers(List.of("mechanical_crafting"), "MechanicalCrafterBlockEntityMixin", "RecipeGridHandlerMixin");
        covers(List.of("cutting"), "SawBlockEntityMixin");
        covers(List.of("splashing", "haunting"), "EncasedFanBlockEntityMixin", "RecipeApplierMixin");
        covers(List.of("filling"), "SpoutBlockEntityMixin");
        covers(List.of("emptying"), "ItemDrainBlockEntityMixin");
        // Each step is a recipe of one of these four.
        covers(List.of("sequenced_assembly"),
                "MechanicalPressBlockEntityMixin", "DeployerBlockEntityMixin", "SawBlockEntityMixin", "SpoutBlockEntityMixin");
    }

    private static void covers(List<String> recipeTypes, String... mixins) {
        if (HookCheck.areInPlace(mixins)) {
            CoveredRecipeTypes.add(recipeTypes.stream()
                    .map(type -> ResourceLocation.fromNamespaceAndPath("create", type))
                    .toList());
        }
    }
}
