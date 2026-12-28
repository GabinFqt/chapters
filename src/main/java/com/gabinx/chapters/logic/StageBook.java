package com.gabinx.chapters.logic;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Datapack + runtime stage definitions and the lock index built from them. Independent of the
 * {@link com.gabinx.chapters.stage.StageManager} singleton so unit tests can own an instance.
 */
public final class StageBook {
    private final ContentCatalog catalog;
    private final Map<Identifier, StageDefinition> datapackDefinitions = new LinkedHashMap<>();
    private final Map<Identifier, StageDefinition> runtimeDefinitions = new LinkedHashMap<>();

    /** Everything built from the merged definitions. Swapped whole, so lock checks never take a lock. */
    private volatile Built built;

    /** @param edges by kind ordinal: contentId → (stageId → flags). A flat array, so a lookup costs one array read */
    private record Built(Map<Identifier, Map<Identifier, RestrictionFlags>>[] edges, LockIndex index) {
        Map<Identifier, Map<Identifier, RestrictionFlags>> edges(ContentKind kind) {
            return edges[kind.ordinal()];
        }
    }

    public StageBook(ContentCatalog catalog) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        rebuildLocked();
    }

    public ContentCatalog catalog() {
        return catalog;
    }

    public synchronized void replaceDatapack(Map<Identifier, StageDefinition> next) {
        setDatapackLocked(next);
        rebuildLocked();
    }

    /** Replaces both kinds of stages with a single rebuild. */
    public synchronized void replaceAll(
            Map<Identifier, StageDefinition> datapack, Collection<StageDefinition> runtime) {
        setDatapackLocked(datapack);
        setRuntimeLocked(runtime);
        rebuildLocked();
    }

    private void setDatapackLocked(Map<Identifier, StageDefinition> next) {
        datapackDefinitions.clear();
        if (next != null) {
            datapackDefinitions.putAll(next);
        }
    }

    private void setRuntimeLocked(Collection<StageDefinition> runtime) {
        runtimeDefinitions.clear();
        if (runtime != null) {
            for (StageDefinition definition : runtime) {
                runtimeDefinitions.put(definition.id(), definition);
            }
        }
    }

    public synchronized void setRuntimeDefinitions(Collection<StageDefinition> runtime) {
        setRuntimeLocked(runtime);
        rebuildLocked();
    }

    private void rebuildLocked() {
        Map<Identifier, StageDefinition> merged = allDefinitionsLocked();
        ContentCatalog catalog = new MemoizedCatalog(this.catalog);

        @SuppressWarnings("unchecked")
        Map<Identifier, Map<Identifier, RestrictionFlags>>[] edgesByKind =
                new Map[ContentKind.values().length];
        LockIndex.Builder index = new LockIndex.Builder();
        for (ContentKind kind : ContentKind.values()) {
            Map<Identifier, Map<Identifier, RestrictionFlags>> collected = new HashMap<>();
            for (StageDefinition def : merged.values()) {
                collectEdges(kind, def, catalog, collected);
            }
            var edges = freezeEdges(collected);
            edgesByKind[kind.ordinal()] = edges;
            index.put(kind, stageIndexFrom(edges));
            for (Restriction flag : kind.clientFlags()) {
                index.put(kind, flag, flagIndexFrom(edges, flag));
            }
        }
        built = new Built(edgesByKind, index.build());
    }

    /** Tags / namespaces first (OR within the stage), then explicit ids replace for that stage. */
    private static void collectEdges(
            ContentKind kind,
            StageDefinition def,
            ContentCatalog catalog,
            Map<Identifier, Map<Identifier, RestrictionFlags>> out
    ) {
        ContentEntries entries = def.entries(kind);
        entries.tags().forEach((tagId, flags) -> {
            for (Identifier id : catalog.inTag(kind, tagId)) {
                putEdgeOr(out, id, def.id(), flags);
            }
        });
        entries.namespaces().forEach((namespace, flags) -> {
            for (Identifier id : catalog.inNamespace(kind, namespace)) {
                putEdgeOr(out, id, def.id(), flags);
            }
        });
        entries.ids().forEach((id, flags) -> putEdgeReplace(out, id, def.id(), flags));
    }

    /** OR-merge flags for the same stage (tag / namespace expansions). */
    private static void putEdgeOr(
            Map<Identifier, Map<Identifier, RestrictionFlags>> map,
            Identifier contentId,
            Identifier stageId,
            RestrictionFlags flags
    ) {
        map.computeIfAbsent(contentId, k -> new LinkedHashMap<>()).merge(stageId, flags, RestrictionFlags::or);
    }

    /** Explicit id replaces any prior flags for this stage (overrides tag / namespace). */
    private static void putEdgeReplace(
            Map<Identifier, Map<Identifier, RestrictionFlags>> map,
            Identifier contentId,
            Identifier stageId,
            RestrictionFlags flags
    ) {
        map.computeIfAbsent(contentId, k -> new LinkedHashMap<>()).put(stageId, flags);
    }

    /** The stages of every locked id, by kind. What clients mirror. */
    public LockIndex index() {
        return built.index;
    }

    public synchronized Map<Identifier, StageDefinition> allDefinitions() {
        return allDefinitionsLocked();
    }

    private Map<Identifier, StageDefinition> allDefinitionsLocked() {
        Map<Identifier, StageDefinition> merged = new LinkedHashMap<>(datapackDefinitions);
        merged.putAll(runtimeDefinitions);
        return merged;
    }

    public synchronized Optional<StageDefinition> get(Identifier stageId) {
        StageDefinition runtime = runtimeDefinitions.get(stageId);
        if (runtime != null) {
            return Optional.of(runtime);
        }
        return Optional.ofNullable(datapackDefinitions.get(stageId));
    }

    /** The definition from the datapacks alone, even while a script replaces it. */
    public synchronized Optional<StageDefinition> getDatapack(Identifier stageId) {
        return Optional.ofNullable(datapackDefinitions.get(stageId));
    }

    public synchronized Set<Identifier> stageIds() {
        Set<Identifier> ids = new LinkedHashSet<>(datapackDefinitions.keySet());
        ids.addAll(runtimeDefinitions.keySet());
        return ids;
    }

    /** Whether the player owns none of the stages that list {@code id}, whatever their flags. */
    public boolean isLocked(ContentKind kind, @Nullable Identifier id, Set<Identifier> ownedStages) {
        return id != null && LockRules.isLocked(index().stages(kind).get(id), ownedStages);
    }

    /**
     * Whether some stage lists {@code id}. Most content is in none: ask this before reading a player's stages, which
     * another mod may own.
     */
    public boolean isListed(ContentKind kind, @Nullable Identifier id) {
        return id != null && built.edges(kind).containsKey(id);
    }

    /** Whether {@code id} is locked and one of its stages enables {@code restriction}. */
    public boolean isRestricted(
            ContentKind kind,
            @Nullable Identifier id,
            Set<Identifier> ownedStages,
            Restriction restriction) {
        return id != null && isRestricted(built.edges(kind).get(id), ownedStages, restriction);
    }

    /**
     * Item restriction including the filled-bucket rule: a bucket counts as restricted while its fluid is.
     *
     * @param bucketFluidId fluid kind held by the item when it is a filled bucket, else {@code null}
     */
    public boolean isItemOrFluidBucketRestricted(
            Identifier itemId,
            @Nullable Identifier bucketFluidId,
            Set<Identifier> ownedStages,
            Restriction restriction) {
        Built current = built;
        return isRestricted(current.edges(ContentKind.ITEM).get(itemId), ownedStages, restriction)
                || (bucketFluidId != null && isRestricted(
                        current.edges(ContentKind.FLUID).get(bucketFluidId), ownedStages, restriction));
    }

    /** True when no item and no fluid is gated, so inventory checks can stop early. */
    public boolean hasNoItemOrFluidLocks() {
        Built current = built;
        return current.edges(ContentKind.ITEM).isEmpty() && current.edges(ContentKind.FLUID).isEmpty();
    }

    /** True when no lock can stop a craft, so the station checks can stop early. Fluids count for filled buckets. */
    public boolean hasNoCraftLocks() {
        return built.edges(ContentKind.RECIPE).isEmpty() && hasNoItemOrFluidLocks();
    }

    /** Whether a stage has a tag or a namespace that only the running server can resolve, such as a dimension tag. */
    public synchronized boolean needsRunningServer() {
        for (StageDefinition def : allDefinitionsLocked().values()) {
            for (ContentKind kind : ContentKind.values()) {
                ContentEntries entries = def.entries(kind);
                if (kind.needsServer() && !(entries.tags().isEmpty() && entries.namespaces().isEmpty())) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Rebuilds every index from the current definitions, after the registries the catalog reads have changed. */
    public synchronized void rebuild() {
        rebuildLocked();
    }

    private static boolean isRestricted(
            Map<Identifier, RestrictionFlags> edges,
            Set<Identifier> ownedStages,
            Restriction restriction
    ) {
        if (edges == null || edges.isEmpty()) {
            return false;
        }
        if (!LockRules.isLocked(edges.keySet(), ownedStages)) {
            return false;
        }
        for (RestrictionFlags flags : edges.values()) {
            if (flags.allows(restriction)) {
                return true;
            }
        }
        return false;
    }

    private static Map<Identifier, Set<Identifier>> stageIndexFrom(
            Map<Identifier, Map<Identifier, RestrictionFlags>> edges
    ) {
        if (edges.isEmpty()) {
            return Map.of();
        }
        Map<Identifier, Set<Identifier>> out = new LinkedHashMap<>(edges.size());
        for (Map.Entry<Identifier, Map<Identifier, RestrictionFlags>> e : edges.entrySet()) {
            out.put(e.getKey(), Set.copyOf(e.getValue().keySet()));
        }
        return Collections.unmodifiableMap(out);
    }

    private static Map<Identifier, Set<Identifier>> flagIndexFrom(
            Map<Identifier, Map<Identifier, RestrictionFlags>> edges,
            Restriction restriction
    ) {
        if (edges.isEmpty()) {
            return Map.of();
        }
        Map<Identifier, Set<Identifier>> out = new LinkedHashMap<>();
        for (Map.Entry<Identifier, Map<Identifier, RestrictionFlags>> e : edges.entrySet()) {
            LinkedHashSet<Identifier> stages = new LinkedHashSet<>();
            for (Map.Entry<Identifier, RestrictionFlags> edge : e.getValue().entrySet()) {
                if (edge.getValue().allows(restriction)) {
                    stages.add(edge.getKey());
                }
            }
            if (!stages.isEmpty()) {
                out.put(e.getKey(), Set.copyOf(stages));
            }
        }
        return out.isEmpty() ? Map.of() : Collections.unmodifiableMap(out);
    }

    private static Map<Identifier, Map<Identifier, RestrictionFlags>> freezeEdges(
            Map<Identifier, Map<Identifier, RestrictionFlags>> source
    ) {
        if (source.isEmpty()) {
            return Map.of();
        }
        Map<Identifier, Map<Identifier, RestrictionFlags>> copy = new LinkedHashMap<>(source.size());
        for (Map.Entry<Identifier, Map<Identifier, RestrictionFlags>> e : source.entrySet()) {
            copy.put(e.getKey(), Map.copyOf(e.getValue()));
        }
        return Collections.unmodifiableMap(copy);
    }
}
