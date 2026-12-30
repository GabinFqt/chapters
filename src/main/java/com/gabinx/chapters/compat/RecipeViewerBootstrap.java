package com.gabinx.chapters.compat;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.hook.InstalledMods;

public final class RecipeViewerBootstrap {
    private RecipeViewerBootstrap() {
    }

    public static void logDetectedRecipeViewers() {
        //? if <26 {
        if (InstalledMods.isUsable("emi")) {
            Chapters.LOGGER.info("Recipe viewer compat detected: EMI");
        }
        //?}
        if (InstalledMods.isUsable("jei")) {
            Chapters.LOGGER.info("Recipe viewer compat detected: JEI");
        }
        if (InstalledMods.isUsable("roughlyenoughitems")) {
            Chapters.LOGGER.info("Recipe viewer compat detected: REI");
        }
    }
}
