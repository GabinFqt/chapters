package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.Set;

/**
 * Resolves tags and namespaces into concrete registry ids so {@link StageBook} can build lock
 * indices without depending on live registries in unit tests.
 */
public interface ContentCatalog {
    Set<ResourceLocation> inTag(ContentKind kind, ResourceLocation tagId);

    Set<ResourceLocation> inNamespace(ContentKind kind, String namespace);

    /** Whether the game has this content. */
    boolean exists(ContentKind kind, ResourceLocation id);

    /** Item id of the filled bucket for this fluid kind, or empty if none. */
    Set<ResourceLocation> bucketItemsForFluid(ResourceLocation fluidKindId);
}
