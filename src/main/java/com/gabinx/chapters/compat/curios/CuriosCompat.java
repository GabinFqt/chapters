package com.gabinx.chapters.compat.curios;

import com.gabinx.chapters.event.LoadingProblems;
import net.neoforged.fml.ModList;

/** Checks the slots of Curios like armour. {@link CuriosSlots} only loads when Curios is there. */
public final class CuriosCompat {
    private CuriosCompat() {
    }

    public static void bootstrap() {
        if (ModList.get().isLoaded("curios")) {
            // A lambda, not a method reference: that would load the class here, outside the catch.
            LoadingProblems.connect("Curios (locks on its slots)", () -> CuriosSlots.register());
        }
    }
}
