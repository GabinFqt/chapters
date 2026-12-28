package com.gabinx.chapters;

import com.gabinx.chapters.logic.ContentCatalog;
import com.gabinx.chapters.logic.ContentKind;
import net.minecraft.resources.Identifier;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** In-memory catalog: a game that has the content the test gives it. */
public final class FixedContentCatalog implements ContentCatalog {
    private final Map<ContentKind, Map<Identifier, Set<Identifier>>> tags = new EnumMap<>(ContentKind.class);
    private final Map<ContentKind, Map<String, Set<Identifier>>> namespaces = new EnumMap<>(ContentKind.class);
    private final Map<Identifier, Identifier> fluidToBucket = new HashMap<>();

    public FixedContentCatalog add(ContentKind kind, Identifier id) {
        members(namespaces, kind, id.getNamespace()).add(id);
        return this;
    }

    public FixedContentCatalog addTag(ContentKind kind, Identifier tagId, Identifier... ids) {
        for (Identifier id : ids) {
            members(tags, kind, tagId).add(id);
            add(kind, id);
        }
        return this;
    }

    public FixedContentCatalog setBucket(Identifier fluidKindId, Identifier bucketItemId) {
        fluidToBucket.put(fluidKindId, bucketItemId);
        return add(ContentKind.ITEM, bucketItemId).add(ContentKind.FLUID, fluidKindId);
    }

    @Override
    public Set<Identifier> inTag(ContentKind kind, Identifier tagId) {
        return Collections.unmodifiableSet(members(tags, kind, tagId));
    }

    @Override
    public Set<Identifier> inNamespace(ContentKind kind, String namespace) {
        return Collections.unmodifiableSet(members(namespaces, kind, namespace));
    }

    @Override
    public boolean exists(ContentKind kind, Identifier id) {
        return inNamespace(kind, id.getNamespace()).contains(id);
    }

    @Override
    public Set<Identifier> bucketItemsForFluid(Identifier fluidKindId) {
        Identifier bucket = fluidToBucket.get(fluidKindId);
        return bucket == null ? Set.of() : Set.of(bucket);
    }

    private static <K> Set<Identifier> members(
            Map<ContentKind, Map<K, Set<Identifier>>> byKind, ContentKind kind, K key) {
        return byKind.computeIfAbsent(kind, k -> new HashMap<>()).computeIfAbsent(key, k -> new LinkedHashSet<>());
    }
}
