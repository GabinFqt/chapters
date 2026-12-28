package com.gabinx.chapters.compat.accessories;

import com.gabinx.chapters.event.LoadingProblems;
import com.gabinx.chapters.hook.InstalledMods;

/** Checks the slots of Accessories like armour. {@link AccessoriesSlots} only loads when Accessories is there. */
public final class AccessoriesCompat {
    private AccessoriesCompat() {
    }

    public static void bootstrap() {
        if (InstalledMods.isUsable("accessories")) {
            // A lambda, not a method reference: that would load the class here, outside the catch.
            LoadingProblems.connect("Accessories (locks on its slots)", () -> AccessoriesSlots.register());
        }
    }
}
