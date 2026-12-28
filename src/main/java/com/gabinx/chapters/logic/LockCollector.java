package com.gabinx.chapters.logic;

import net.minecraft.resources.Identifier;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Turns the entries of every stage for one {@link ContentKind} into locks by content id. Used once per rebuild. */
final class LockCollector {
    private final ContentKind kind;
    private final ContentCatalog catalog;
    /** Content id → stage → how that stage lists it. */
    private final Map<Identifier, Map<Identifier, Listing>> whole = new HashMap<>();
    /** Item id → components → stage → how that stage lists such a stack. */
    private final Map<Identifier, Map<String, Map<Identifier, Listing>>> variants = new HashMap<>();

    private final Map<Map<Identifier, Set<Identifier>>, Set<Identifier>> stageSets = new HashMap<>();

    /** @param with the stages needed next to the one that lists the content */
    private record Listing(RestrictionFlags flags, Set<Identifier> with) {
        /** For one stage that lists the same content twice: every restriction and every condition counts. */
        Listing or(Listing other) {
            if (equals(other)) {
                return this;
            }
            Set<Identifier> both = new LinkedHashSet<>(with);
            both.addAll(other.with);
            return new Listing(flags.or(other.flags), both);
        }
    }

    LockCollector(ContentKind kind, ContentCatalog catalog) {
        this.kind = kind;
        this.catalog = catalog;
    }

    /** Tags and namespaces first (OR within the stage), then explicit ids replace what those gave for that stage. */
    void add(StageDefinition stage) {
        ContentEntries entries = stage.entries(kind);
        if (entries.listed().isEmpty()) {
            return;
        }
        Set<Identifier> excluded = new HashSet<>();
        entries.excluded().forEach(entry -> excluded.addAll(idsOf(entry)));
        for (ContentEntry entry : entries.listed()) {
            if (entry.by() != ContentEntry.Selector.ID) {
                Listing listing = listing(entry, stage.id());
                for (Identifier id : idsOf(entry)) {
                    if (!excluded.contains(id)) {
                        put(id, stage.id(), entry, listing, false);
                    }
                }
            }
        }
        Set<Identifier> explicit = new HashSet<>();
        for (ContentEntry entry : entries.listed()) {
            if (entry.by() == ContentEntry.Selector.ID) {
                boolean first = entry.options().components() == null && explicit.add(entry.id());
                put(entry.id(), stage.id(), entry, listing(entry, stage.id()), first);
            }
        }
    }

    private Set<Identifier> idsOf(ContentEntry entry) {
        return switch (entry.by()) {
            case ID -> Set.of(entry.id());
            case TAG -> catalog.inTag(kind, entry.id());
            case MOD -> catalog.inNamespace(kind, entry.namespace());
        };
    }

    private static Listing listing(ContentEntry entry, Identifier stage) {
        Set<Identifier> with = entry.options().with();
        if (with.contains(stage)) {
            with = new LinkedHashSet<>(with);
            with.remove(stage);
        }
        return new Listing(entry.options().flags(), with);
    }

    private void put(
            Identifier id, Identifier stage, ContentEntry entry, Listing listing, boolean replaces) {
        String components = entry.options().components();
        Map<Identifier, Listing> byStage;
        if (components == null) {
            byStage = whole.computeIfAbsent(id, key -> new LinkedHashMap<>());
        } else if (kind == ContentKind.ITEM) {
            byStage = variants.computeIfAbsent(id, key -> new TreeMap<>())
                    .computeIfAbsent(components, key -> new LinkedHashMap<>());
        } else {
            // Reported by StageContentCheck. Locking all of it would be more than the pack asked for.
            return;
        }
        if (replaces) {
            byStage.put(stage, listing);
        } else {
            byStage.merge(stage, listing, Listing::or);
        }
    }

    /** Gives {@code index} what it holds of this kind, and returns the locks for the checks. */
    Map<Identifier, ContentLock> finish(LockIndex.Builder index) {
        if (whole.isEmpty() && variants.isEmpty()) {
            return Map.of();
        }
        Map<Identifier, ContentLock> locks = new LinkedHashMap<>();
        Map<Identifier, Set<Identifier>> stagesById = new LinkedHashMap<>();
        whole.forEach((id, byStage) -> {
            Set<Identifier> stages = stagesOf(byStage);
            stagesById.put(id, stages);
            locks.put(id, new ContentLock(stages, flagsOf(byStage), List.of()));
        });
        index.put(kind, stagesById);
        for (Restriction flag : kind.clientFlags()) {
            index.put(kind, flag, stagesWith(flag, stagesById));
        }
        if (!variants.isEmpty()) {
            Map<Identifier, List<VariantLock>> byItem = new TreeMap<>();
            variants.forEach((id, byComponents) -> byItem.put(id, byComponents.entrySet().stream()
                    .map(entry -> new VariantLock(entry.getKey(), stagesOf(entry.getValue()), flagsOf(entry.getValue())))
                    .toList()));
            index.putVariants(byItem);
            ItemVariant.readAll(byItem, catalog::itemVariant).forEach((id, read) -> locks.merge(
                    id, new ContentLock(Set.of(), RestrictionFlags.ALL, read), (lock, added) -> lock.with(read)));
        }
        return Collections.unmodifiableMap(locks);
    }

    /** One object for equal answers: most content of a stage is locked by that stage alone. */
    private Set<Identifier> stagesOf(Map<Identifier, Listing> byStage) {
        Map<Identifier, Set<Identifier>> withOf = new HashMap<>();
        byStage.forEach((stage, listing) -> withOf.put(stage, listing.with));
        return stageSets.computeIfAbsent(withOf, StageGroups::of);
    }

    private static RestrictionFlags flagsOf(Map<Identifier, Listing> byStage) {
        RestrictionFlags flags = null;
        for (Listing listing : byStage.values()) {
            flags = flags == null ? listing.flags : flags.or(listing.flags);
        }
        return flags;
    }

    private Map<Identifier, Set<Identifier>> stagesWith(
            Restriction flag, Map<Identifier, Set<Identifier>> stagesById) {
        Map<Identifier, Set<Identifier>> out = new LinkedHashMap<>();
        whole.forEach((id, byStage) -> {
            Set<Identifier> enabling = new LinkedHashSet<>();
            byStage.forEach((stage, listing) -> {
                if (listing.flags.allows(flag)) {
                    enabling.add(stage);
                }
            });
            if (enabling.size() == byStage.size()) {
                out.put(id, stagesById.get(id));
            } else if (!enabling.isEmpty()) {
                out.put(id, Set.copyOf(enabling));
            }
        });
        return out;
    }
}
