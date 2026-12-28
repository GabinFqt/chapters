package com.gabinx.chapters.stage;

import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Recipe types of other mods whose machines ask before they craft. Chapters only sees recipes, so without this list the
 * load report would call them open. By id, because a mod declares them before the game has its registries.
 */
public final class CoveredRecipeTypes {
    private static final Set<ResourceLocation> TYPES = ConcurrentHashMap.newKeySet();

    private CoveredRecipeTypes() {
    }

    /** Called while mods are constructed or set up. */
    public static void add(Collection<ResourceLocation> types) {
        TYPES.addAll(types);
    }

    public static boolean contains(ResourceLocation type) {
        return TYPES.contains(type);
    }
}
