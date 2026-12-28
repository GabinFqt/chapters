package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The entries of one stage for one {@link ContentKind}, in the order they are written.
 *
 * @param excluded what the {@code #tag} and {@code @mod} entries leave out, written with a {@code !}
 */
public record ContentEntries(List<ContentEntry> listed, List<ContentEntry> excluded) {
    public static final ContentEntries NONE = new ContentEntries(List.of(), List.of());

    public ContentEntries {
        listed = List.copyOf(listed);
        excluded = List.copyOf(excluded);
    }

    /** The plain ids with their flags. Entries for some stacks of an item only are left out, here and below. */
    public Map<ResourceLocation, RestrictionFlags> ids() {
        return flagsOf(ContentEntry.Selector.ID, ContentEntry::id);
    }

    public Map<ResourceLocation, RestrictionFlags> tags() {
        return flagsOf(ContentEntry.Selector.TAG, ContentEntry::id);
    }

    public Map<String, RestrictionFlags> namespaces() {
        return flagsOf(ContentEntry.Selector.MOD, ContentEntry::namespace);
    }

    private <K> Map<K, RestrictionFlags> flagsOf(ContentEntry.Selector by, Function<ContentEntry, K> key) {
        Map<K, RestrictionFlags> flags = new LinkedHashMap<>();
        for (ContentEntry entry : listed) {
            if (entry.by() == by && entry.options().components() == null) {
                flags.merge(key.apply(entry), entry.options().flags(), RestrictionFlags::or);
            }
        }
        return flags;
    }
}
