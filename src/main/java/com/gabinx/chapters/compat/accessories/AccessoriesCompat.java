package com.gabinx.chapters.compat.accessories;

import com.gabinx.chapters.event.LoadingProblems;
import net.neoforged.fml.ModList;

/** Checks the slots of Accessories like armour. {@link AccessoriesSlots} only loads when Accessories is there. */
public final class AccessoriesCompat {
    private AccessoriesCompat() {
    }

    public static void bootstrap() {
        if (ModList.get().isLoaded("accessories")) {
            // A lambda, not a method reference: that would load the class here, outside the catch.
            LoadingProblems.connect("Accessories (locks on its slots)", () -> AccessoriesSlots.register());
        }
    }
}
