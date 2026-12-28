package com.gabinx.chapters;

import com.gabinx.chapters.logic.ContentCatalog;
import com.gabinx.chapters.logic.ContentKind;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** In-memory catalog: a game that has the content the test gives it. */
public final class FixedContentCatalog implements ContentCatalog {
    private final Map<ContentKind, Map<ResourceLocation, Set<ResourceLocation>>> tags = new EnumMap<>(ContentKind.class);
    private final Map<ContentKind, Map<String, Set<ResourceLocation>>> namespaces = new EnumMap<>(ContentKind.class);
    private final Map<ResourceLocation, ResourceLocation> fluidToBucket = new HashMap<>();

    public FixedContentCatalog add(ContentKind kind, ResourceLocation id) {
        members(namespaces, kind, id.getNamespace()).add(id);
        return this;
    }

    public FixedContentCatalog addTag(ContentKind kind, ResourceLocation tagId, ResourceLocation... ids) {
        for (ResourceLocation id : ids) {
            members(tags, kind, tagId).add(id);
            add(kind, id);
        }
        return this;
    }

    public FixedContentCatalog setBucket(ResourceLocation fluidKindId, ResourceLocation bucketItemId) {
        fluidToBucket.put(fluidKindId, bucketItemId);
        return add(ContentKind.ITEM, bucketItemId).add(ContentKind.FLUID, fluidKindId);
    }

    @Override
    public Set<ResourceLocation> inTag(ContentKind kind, ResourceLocation tagId) {
        return Collections.unmodifiableSet(members(tags, kind, tagId));
    }

    @Override
    public Set<ResourceLocation> inNamespace(ContentKind kind, String namespace) {
        return Collections.unmodifiableSet(members(namespaces, kind, namespace));
    }

    @Override
    public boolean exists(ContentKind kind, ResourceLocation id) {
        return inNamespace(kind, id.getNamespace()).contains(id);
    }

    @Override
    public Set<ResourceLocation> bucketItemsForFluid(ResourceLocation fluidKindId) {
        ResourceLocation bucket = fluidToBucket.get(fluidKindId);
        return bucket == null ? Set.of() : Set.of(bucket);
    }

    private static <K> Set<ResourceLocation> members(
            Map<ContentKind, Map<K, Set<ResourceLocation>>> byKind, ContentKind kind, K key) {
        return byKind.computeIfAbsent(kind, k -> new HashMap<>()).computeIfAbsent(key, k -> new LinkedHashSet<>());
    }
}
