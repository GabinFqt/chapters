package com.gabinx.chapters.logic;

import com.mojang.serialization.DataResult;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Remembers each tag and namespace lookup for the length of one index rebuild. Namespace lookups scan a whole
 * registry, so stages that repeat {@code @mod} entries would otherwise scan it once per entry.
 */
final class MemoizedCatalog implements ContentCatalog {
    private final ContentCatalog source;
    private final Map<ContentKind, Map<Identifier, Set<Identifier>>> tags = new HashMap<>();
    private final Map<ContentKind, Map<String, Set<Identifier>>> namespaces = new HashMap<>();

    MemoizedCatalog(ContentCatalog source) {
        this.source = source;
    }

    private static <K> Set<Identifier> memo(
            Map<ContentKind, Map<K, Set<Identifier>>> cache,
            ContentKind kind,
            K key,
            Function<K, Set<Identifier>> lookup) {
        return cache.computeIfAbsent(kind, k -> new HashMap<>())
                .computeIfAbsent(key, k -> Set.copyOf(lookup.apply(k)));
    }

    @Override
    public Set<Identifier> inTag(ContentKind kind, Identifier tagId) {
        return memo(tags, kind, tagId, id -> source.inTag(kind, id));
    }

    @Override
    public Set<Identifier> inNamespace(ContentKind kind, String namespace) {
        return memo(namespaces, kind, namespace, name -> source.inNamespace(kind, name));
    }

    @Override
    public boolean exists(ContentKind kind, Identifier id) {
        return source.exists(kind, id);
    }

    @Override
    public boolean advancementExists(Identifier id) {
        return source.advancementExists(id);
    }

    @Override
    public Set<Identifier> bucketItemsForFluid(Identifier fluidKindId) {
        return source.bucketItemsForFluid(fluidKindId);
    }

    @Override
    public DataResult<Predicate<ItemStack>> itemVariant(String components) {
        return source.itemVariant(components);
    }
}
