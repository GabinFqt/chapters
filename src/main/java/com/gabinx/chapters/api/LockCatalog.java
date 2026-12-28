package com.gabinx.chapters.api;

import com.gabinx.chapters.logic.KindLookup;
import com.gabinx.chapters.stage.RegistryContentCatalog;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;

import java.util.Set;

/**
 * The content that exists of one {@link LockKind}. Chapters asks it when it reads the stages, never when it checks a
 * lock, so a slow answer costs a moment of the load and nothing afterwards.
 */
public interface LockCatalog {
    /** Whether this content exists. An entry whose id does not is reported to the pack author. */
    boolean exists(ResourceLocation id);

    /** What {@code @namespace} locks. */
    Set<ResourceLocation> inNamespace(String namespace);

    /** What {@code #tagId} locks. Empty for a kind without tags: such an entry is then reported as a mistake. */
    default Set<ResourceLocation> inTag(ResourceLocation tagId) {
        return Set.of();
    }

    /** The content of a registry that the game fills before any world, such as blocks or entity types, with its tags. */
    static LockCatalog ofRegistry(Registry<?> registry) {
        KindLookup lookup = RegistryContentCatalog.ofRegistry(registry);
        return new LockCatalog() {
            @Override
            public boolean exists(ResourceLocation id) {
                return lookup.exists(id);
            }

            @Override
            public Set<ResourceLocation> inNamespace(String namespace) {
                return lookup.inNamespace(namespace);
            }

            @Override
            public Set<ResourceLocation> inTag(ResourceLocation tagId) {
                return lookup.inTag(tagId);
            }
        };
    }
}
