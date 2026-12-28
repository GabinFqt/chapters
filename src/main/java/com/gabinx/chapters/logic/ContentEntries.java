package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** The entries of one stage for one {@link ContentKind}: plain ids, {@code #tag} ids and {@code @mod} namespaces. */
public record ContentEntries(
        Map<ResourceLocation, RestrictionFlags> ids,
        Map<ResourceLocation, RestrictionFlags> tags,
        Map<String, RestrictionFlags> namespaces) {
    public static final ContentEntries NONE = new ContentEntries(Map.of(), Map.of(), Map.of());

    /** Empty entries that a parser can fill. */
    public static ContentEntries mutable() {
        return new ContentEntries(new LinkedHashMap<>(), new LinkedHashMap<>(), new LinkedHashMap<>());
    }

    public ContentEntries frozen() {
        return new ContentEntries(freeze(ids), freeze(tags), freeze(namespaces));
    }

    private static <K> Map<K, RestrictionFlags> freeze(Map<K, RestrictionFlags> source) {
        return source.isEmpty() ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(source));
    }
}
