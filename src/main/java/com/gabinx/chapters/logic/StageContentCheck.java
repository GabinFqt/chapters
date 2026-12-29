package com.gabinx.chapters.logic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Finds stage entries that lock nothing because the game has no such content. Kinds from an optional mod are left
 * out: they are documented as accepted without it.
 */
public final class StageContentCheck {
    /** The kinds that one {@code @mod} line in the item list fills. */
    private static final List<ContentKind> ITEM_FAMILY = Arrays.stream(ContentKind.values())
            .filter(kind -> kind == ContentKind.ITEM || kind.followsItemNamespaces())
            .toList();
    private static final List<ContentKind> CHECKED = Arrays.stream(ContentKind.values())
            .filter(kind -> !kind.isFromOptionalMod())
            .toList();

    private StageContentCheck() {
    }

    public static void check(Collection<StageDefinition> definitions, ContentCatalog source, StageProblems problems) {
        ContentCatalog catalog = new MemoizedCatalog(source);
        for (StageDefinition def : definitions) {
            Consumer<String> out = problems.forStage(def.id());
            for (ContentKind kind : CHECKED) {
                ids(def, kind, catalog, out);
            }
            for (ContentKind kind : CHECKED) {
                tags(def, kind, catalog, out);
            }
            namespaces(def, ITEM_FAMILY, catalog, out);
            for (ContentKind kind : CHECKED) {
                if (!ITEM_FAMILY.contains(kind)) {
                    namespaces(def, List.of(kind), catalog, out);
                }
            }
            wholeMods(def, catalog, out);
            grants(def, catalog, out);
            def.content().forEach((kind, entries) -> {
                lootReplacements(entries, catalog, out);
                exclusions(kind, entries, out);
                components(kind, entries, catalog, out);
            });
        }
    }

    private static void ids(StageDefinition def, ContentKind kind, ContentCatalog catalog, Consumer<String> out) {
        for (ContentEntry entry : both(def.entries(kind))) {
            if (entry.by() == ContentEntry.Selector.ID && !catalog.exists(kind, entry.id())) {
                boolean isMod = kind == ContentKind.ITEM && entry.id().getNamespace().equals("mod");
                out.accept("unknown " + kind.noun() + " '" + entry.id() + "'" + (isMod
                        ? ". For everything of a mod, write '" + ContentEntry.WHOLE_MOD_PREFIX + entry.id().getPath() + "'" : ""));
            }
        }
    }

    private static void tags(StageDefinition def, ContentKind kind, ContentCatalog catalog, Consumer<String> out) {
        for (ContentEntry entry : both(def.entries(kind))) {
            if (entry.by() == ContentEntry.Selector.TAG && catalog.inTag(kind, entry.id()).isEmpty()) {
                out.accept(kind.tagNoun() == null
                        ? kind.noun() + " tag '#" + entry.id() + "' is empty or unknown"
                        : kind.tagNoun() + " '" + entry.id() + "' is unknown or matches no " + kind.noun());
            }
        }
    }

    private static List<ContentEntry> both(ContentEntries entries) {
        if (entries.excluded().isEmpty()) {
            return entries.listed();
        }
        List<ContentEntry> all = new ArrayList<>(entries.listed());
        all.addAll(entries.excluded());
        return all;
    }

    /**
     * One line can fill the lists of a whole family, so it is wrong only when it matches nothing in any of them. The mod
     * may have content of another kind, such as items for a line that asks for its fluids, so only the kinds asked count.
     */
    private static void namespaces(
            StageDefinition def, List<ContentKind> family, ContentCatalog catalog, Consumer<String> out) {
        List<ContentKind> checked = family.stream().filter(CHECKED::contains).toList();
        Set<String> written = new LinkedHashSet<>();
        for (ContentKind kind : checked) {
            written.addAll(modsOf(def, kind));
        }
        for (String namespace : written) {
            boolean found = family.stream().anyMatch(kind -> modsOf(def, kind).contains(namespace)
                    && !catalog.inNamespace(kind, namespace).isEmpty());
            if (!found) {
                out.accept("'@" + namespace + "' matches no " + checked.stream()
                        .filter(kind -> modsOf(def, kind).contains(namespace))
                        .map(ContentKind::noun)
                        .collect(Collectors.joining(" or ")));
            }
        }
    }

    /** Few mods have content of every kind, so only one without any is wrong. */
    private static void wholeMods(StageDefinition def, ContentCatalog catalog, Consumer<String> out) {
        Set<String> written = def.content().values().stream()
                .flatMap(entries -> entries.listed().stream())
                .filter(entry -> entry.by() == ContentEntry.Selector.WHOLE_MOD)
                .map(ContentEntry::namespace)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        for (String namespace : written) {
            if (def.content().keySet().stream().allMatch(kind -> catalog.inNamespace(kind, namespace).isEmpty())) {
                out.accept("'" + ContentEntry.WHOLE_MOD_PREFIX + namespace + "' matches nothing: the game has no content of such a mod");
            }
        }
    }

    private static void grants(StageDefinition def, ContentCatalog catalog, Consumer<String> out) {
        def.grants().entries().forEach((trigger, entries) -> {
            for (ContentEntry entry : entries) {
                boolean found = trigger.kind() == null ? catalog.advancementExists(entry.id())
                        : entry.by() == ContentEntry.Selector.ID ? catalog.exists(trigger.kind(), entry.id())
                        : !GrantIndex.idsOf(trigger, entry, catalog).isEmpty();
                if (!found) {
                    out.accept(StageGrants.KEY + " " + trigger.key() + ": the game has no '" + entry.text() + "'");
                }
            }
        });
    }

    private static void lootReplacements(ContentEntries entries, ContentCatalog catalog, Consumer<String> out) {
        entries.listed().stream()
                .map(entry -> entry.options().lootReplacement())
                .filter(item -> item != null && !catalog.exists(ContentKind.ITEM, item))
                .distinct()
                .forEach(item -> out.accept(EntryOptions.LOOT_REPLACEMENT + " names the unknown item '" + item
                        + "', so locked loot is only taken out"));
    }

    private static Set<String> modsOf(StageDefinition def, ContentKind kind) {
        return def.entries(kind).listed().stream()
                .filter(entry -> entry.by() == ContentEntry.Selector.MOD)
                .map(ContentEntry::namespace)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** An exclusion only does something next to a group. An id that is also listed by itself stays locked. */
    private static void exclusions(ContentKind kind, ContentEntries entries, Consumer<String> out) {
        if (entries.excluded().isEmpty()) {
            return;
        }
        if (entries.listed().stream().allMatch(entry -> entry.by() == ContentEntry.Selector.ID)) {
            out.accept("the " + kind.noun() + " entries have a '!' but no #tag or @mod to take it out of");
        }
        Set<String> listed = entries.listed().stream().map(ContentEntry::text).collect(Collectors.toSet());
        for (ContentEntry entry : entries.excluded()) {
            if (listed.contains(entry.text())) {
                out.accept("'" + entry.text() + "' is listed with and without '!'");
            }
        }
    }

    private static void components(
            ContentKind kind, ContentEntries entries, ContentCatalog catalog, Consumer<String> out) {
        for (ContentEntry entry : entries.listed()) {
            String components = entry.options().components();
            if (components == null) {
                continue;
            }
            if (kind != ContentKind.ITEM) {
                out.accept("'" + entry.text() + "' has components, which only items have, so it locks nothing");
            } else {
                catalog.itemVariant(components).error().ifPresent(error -> out.accept(
                        "the components of '" + entry.text() + "' cannot be read, so it locks nothing: " + error.message()));
            }
        }
    }
}
