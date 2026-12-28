package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.Set;

/** Where the ids of one {@link ContentKind} come from. Only asked while the lock index is built, never by a lock check. */
public interface KindLookup {
    Set<ResourceLocation> inTag(ResourceLocation tagId);

    Set<ResourceLocation> inNamespace(String namespace);

    /** Whether the game has this content, for the report of mistakes. */
    boolean exists(ResourceLocation id);
}
