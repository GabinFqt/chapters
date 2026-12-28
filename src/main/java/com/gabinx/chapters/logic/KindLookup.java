package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.Set;
import java.util.stream.Stream;

/** Where the ids of one {@link ContentKind} come from. Only asked while the lock index is built, never by a lock check. */
public interface KindLookup {
    Set<ResourceLocation> inTag(ResourceLocation tagId);

    Set<ResourceLocation> inNamespace(String namespace);

    /** Whether the game has this content, for the report of mistakes. */
    boolean exists(ResourceLocation id);

    /** Every id, to complete a command. Empty when there is no list to give. */
    default Stream<ResourceLocation> ids() {
        return Stream.empty();
    }

    /** Every tag, or whatever the groups of the kind are, to complete a command. */
    default Stream<ResourceLocation> tags() {
        return Stream.empty();
    }
}
