package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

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
    private final Map<ResourceLocation, Map<ResourceLocation, Listing>> whole = new HashMap<>();
    /** Item id → components → stage → how that stage lists such a stack. */
    private final Map<ResourceLocation, Map<String, Map<ResourceLocation, Listing>>> variants = new HashMap<>();

    private final Map<Map<ResourceLocation, Set<ResourceLocation>>, Set<ResourceLocation>> stageSets = new HashMap<>();

    /**
     * @param with            the stages needed next to the one that lists the content
     * @param lootReplacement {@code null} for none
     */
    private record Listing(
            RestrictionFlags flags, Set<ResourceLocation> with, @Nullable ResourceLocation lootReplacement) {
        /** For one stage that lists the same content twice: every restriction and every condition counts. */
        Listing or(Listing other) {
            if (equals(other)) {
                return this;
            }
            Set<ResourceLocation> both = new LinkedHashSet<>(with);
            both.addAll(other.with);
            return new Listing(
                    flags.or(other.flags), both, lootReplacement != null ? lootReplacement : other.lootReplacement);
        }
    }

    /** Two stages that list the same content and do not stop the same things. */
    private final Map<List<ResourceLocation>, FlagConflict> conflicts = new LinkedHashMap<>();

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
        Set<ResourceLocation> excluded = new HashSet<>();
        entries.excluded().forEach(entry -> excluded.addAll(idsOf(entry)));
        for (ContentEntry entry : entries.listed()) {
            if (entry.by() != ContentEntry.Selector.ID) {
                Listing listing = listing(entry, stage.id());
                for (ResourceLocation id : idsOf(entry)) {
                    if (!excluded.contains(id)) {
                        put(id, stage.id(), entry, listing, false);
                    }
                }
            }
        }
        Set<ResourceLocation> explicit = new HashSet<>();
        for (ContentEntry entry : entries.listed()) {
            if (entry.by() == ContentEntry.Selector.ID) {
                boolean first = entry.options().components() == null && explicit.add(entry.id());
                put(entry.id(), stage.id(), entry, listing(entry, stage.id()), first);
            }
        }
    }

    private Set<ResourceLocation> idsOf(ContentEntry entry) {
        return switch (entry.by()) {
            case ID -> Set.of(entry.id());
            case TAG -> catalog.inTag(kind, entry.id());
            case MOD, WHOLE_MOD -> catalog.inNamespace(kind, entry.namespace());
        };
    }

    private Listing listing(ContentEntry entry, ResourceLocation stage) {
        Set<ResourceLocation> with = entry.options().with();
        if (with.contains(stage)) {
            with = new LinkedHashSet<>(with);
            with.remove(stage);
        }
        RestrictionFlags flags = entry.options().flags();
        // A replacement given to a whole stage is not about its structures, whose chests would be empty with this flag.
        ResourceLocation replacement = kind == ContentKind.ITEM || kind == ContentKind.FLUID || kind == ContentKind.ENCHANTMENT
                ? entry.options().lootReplacement()
                : null;
        return new Listing(replacement == null ? flags : flags.with(Restriction.LOOT), with, replacement);
    }

    private void put(
            ResourceLocation id, ResourceLocation stage, ContentEntry entry, Listing listing, boolean replaces) {
        String components = entry.options().components();
        Map<ResourceLocation, Listing> byStage;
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
    Map<ResourceLocation, ContentLock> finish(LockIndex.Builder index) {
        if (whole.isEmpty() && variants.isEmpty()) {
            return Map.of();
        }
        Map<ResourceLocation, ContentLock> locks = new LinkedHashMap<>();
        Map<ResourceLocation, Set<ResourceLocation>> stagesById = new LinkedHashMap<>();
        whole.forEach((id, byStage) -> {
            findConflicts(id, byStage);
            Set<ResourceLocation> stages = stagesOf(byStage);
            stagesById.put(id, stages);
            locks.put(id, new ContentLock(stages, flagsOf(byStage), List.of(), replacementOf(byStage)));
        });
        index.put(kind, stagesById);
        for (Restriction flag : kind.clientFlags()) {
            index.put(kind, flag, stagesWith(flag, stagesById));
        }
        if (!variants.isEmpty()) {
            Map<ResourceLocation, List<VariantLock>> byItem = new TreeMap<>();
            variants.forEach((id, byComponents) -> byItem.put(id, byComponents.entrySet().stream()
                    .map(entry -> new VariantLock(
                            entry.getKey(), stagesOf(entry.getValue()), flagsOf(entry.getValue()), replacementOf(entry.getValue())))
                    .toList()));
            index.putVariants(byItem);
            ItemVariant.readAll(byItem, catalog::itemVariant).forEach((id, read) -> locks.merge(
                    id, new ContentLock(Set.of(), RestrictionFlags.ALL, read, null), (lock, added) -> lock.with(read)));
        }
        return Collections.unmodifiableMap(locks);
    }

    List<FlagConflict> conflicts() {
        return List.copyOf(conflicts.values());
    }

    /** Against the first stage only: three stages that differ are said twice, not three times. */
    private void findConflicts(ResourceLocation id, Map<ResourceLocation, Listing> byStage) {
        if (byStage.size() < 2) {
            return;
        }
        Map.Entry<ResourceLocation, Listing> first = null;
        for (Map.Entry<ResourceLocation, Listing> other : byStage.entrySet()) {
            if (first == null) {
                first = other;
            } else if (!first.getValue().flags.equals(other.getValue().flags)) {
                conflicts.merge(List.of(first.getKey(), other.getKey()),
                        new FlagConflict(kind, first.getKey(), other.getKey(), id, 1), FlagConflict::plus);
            }
        }
    }

    /** One object for equal answers: most content of a stage is locked by that stage alone. */
    private Set<ResourceLocation> stagesOf(Map<ResourceLocation, Listing> byStage) {
        Map<ResourceLocation, Set<ResourceLocation>> withOf = new HashMap<>();
        byStage.forEach((stage, listing) -> withOf.put(stage, listing.with));
        return stageSets.computeIfAbsent(withOf, StageGroups::of);
    }

    private static RestrictionFlags flagsOf(Map<ResourceLocation, Listing> byStage) {
        RestrictionFlags flags = null;
        for (Listing listing : byStage.values()) {
            flags = flags == null ? listing.flags : flags.or(listing.flags);
        }
        return flags;
    }

    /** The first stage that has one decides. */
    @Nullable
    private static ResourceLocation replacementOf(Map<ResourceLocation, Listing> byStage) {
        for (Listing listing : byStage.values()) {
            if (listing.lootReplacement != null) {
                return listing.lootReplacement;
            }
        }
        return null;
    }

    private Map<ResourceLocation, Set<ResourceLocation>> stagesWith(
            Restriction flag, Map<ResourceLocation, Set<ResourceLocation>> stagesById) {
        Map<ResourceLocation, Set<ResourceLocation>> out = new LinkedHashMap<>();
        whole.forEach((id, byStage) -> {
            Set<ResourceLocation> enabling = new LinkedHashSet<>();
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
