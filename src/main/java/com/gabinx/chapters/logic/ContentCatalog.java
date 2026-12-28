package com.gabinx.chapters.logic;

import net.minecraft.resources.Identifier;

import java.util.Set;

/**
 * Resolves tags and namespaces into concrete registry ids so {@link StageBook} can build lock
 * indices without depending on live registries in unit tests.
 */
public interface ContentCatalog {
    Set<Identifier> inTag(ContentKind kind, Identifier tagId);

    Set<Identifier> inNamespace(ContentKind kind, String namespace);

    /** Whether the game has this content. */
    boolean exists(ContentKind kind, Identifier id);

    /** Item id of the filled bucket for this fluid kind, or empty if none. */
    Set<Identifier> bucketItemsForFluid(Identifier fluidKindId);
}
