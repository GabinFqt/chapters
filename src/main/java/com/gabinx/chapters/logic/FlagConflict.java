package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

/**
 * Two stages that list the same content with different flags. While a player has neither, everything that one of them
 * stops is stopped, so the exception that the other one makes does nothing. Found while the locks are built.
 *
 * @param example the first content of {@code count}
 */
record FlagConflict(ContentKind kind, ResourceLocation first, ResourceLocation second, ResourceLocation example, int count) {
    FlagConflict plus(FlagConflict more) {
        return new FlagConflict(kind, first, second, example, count + more.count);
    }
}
