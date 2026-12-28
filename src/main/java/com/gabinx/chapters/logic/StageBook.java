package com.gabinx.chapters.logic;

import com.gabinx.chapters.stage.StageDefinition;
import net.minecraft.resources.ResourceLocation;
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
    private final Map<ResourceLocation, StageDefinition> datapackDefinitions = new LinkedHashMap<>();
    private final Map<ResourceLocation, StageDefinition> runtimeDefinitions = new LinkedHashMap<>();

    /** Everything built from the merged definitions. Swapped whole, so lock checks never take a lock. */
    private volatile Built built;

    /** @param edges by kind ordinal: contentId → (stageId → flags). A flat array, so a lookup costs one array read */
    private record Built(Map<ResourceLocation, Map<ResourceLocation, RestrictionFlags>>[] edges, LockIndex index) {
        Map<ResourceLocation, Map<ResourceLocation, RestrictionFlags>> edges(ContentKind kind) {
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

    public synchronized void replaceDatapack(Map<ResourceLocation, StageDefinition> next) {
        setDatapackLocked(next);
        rebuildLocked();
    }

    /** Replaces both kinds of stages with a single rebuild. */
    public synchronized void replaceAll(
            Map<ResourceLocation, StageDefinition> datapack, Collection<StageDefinition> runtime) {
        setDatapackLocked(datapack);
        setRuntimeLocked(runtime);
        rebuildLocked();
    }

    private void setDatapackLocked(Map<ResourceLocation, StageDefinition> next) {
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
        Map<ResourceLocation, StageDefinition> merged = allDefinitionsLocked();
        ContentCatalog catalog = new MemoizedCatalog(this.catalog);

        @SuppressWarnings("unchecked")
        Map<ResourceLocation, Map<ResourceLocation, RestrictionFlags>>[] edgesByKind =
                new Map[ContentKind.values().length];
        LockIndex.Builder index = new LockIndex.Builder();
        for (ContentKind kind : ContentKind.values()) {
            Map<ResourceLocation, Map<ResourceLocation, RestrictionFlags>> collected = new HashMap<>();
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
            Map<ResourceLocation, Map<ResourceLocation, RestrictionFlags>> out
    ) {
        ContentEntries entries = def.entries(kind);
        entries.tags().forEach((tagId, flags) -> {
            for (ResourceLocation id : catalog.inTag(kind, tagId)) {
                putEdgeOr(out, id, def.id(), flags);
            }
        });
        entries.namespaces().forEach((namespace, flags) -> {
            for (ResourceLocation id : catalog.inNamespace(kind, namespace)) {
                putEdgeOr(out, id, def.id(), flags);
            }
        });
        entries.ids().forEach((id, flags) -> putEdgeReplace(out, id, def.id(), flags));
    }

    /** OR-merge flags for the same stage (tag / namespace expansions). */
    private static void putEdgeOr(
            Map<ResourceLocation, Map<ResourceLocation, RestrictionFlags>> map,
            ResourceLocation contentId,
            ResourceLocation stageId,
            RestrictionFlags flags
    ) {
        map.computeIfAbsent(contentId, k -> new LinkedHashMap<>()).merge(stageId, flags, RestrictionFlags::or);
    }

    /** Explicit id replaces any prior flags for this stage (overrides tag / namespace). */
    private static void putEdgeReplace(
            Map<ResourceLocation, Map<ResourceLocation, RestrictionFlags>> map,
            ResourceLocation contentId,
            ResourceLocation stageId,
            RestrictionFlags flags
    ) {
        map.computeIfAbsent(contentId, k -> new LinkedHashMap<>()).put(stageId, flags);
    }

    /** The stages of every locked id, by kind. What clients mirror. */
    public LockIndex index() {
        return built.index;
    }

    public synchronized Map<ResourceLocation, StageDefinition> allDefinitions() {
        return allDefinitionsLocked();
    }

    private Map<ResourceLocation, StageDefinition> allDefinitionsLocked() {
        Map<ResourceLocation, StageDefinition> merged = new LinkedHashMap<>(datapackDefinitions);
        merged.putAll(runtimeDefinitions);
        return merged;
    }

    public synchronized Optional<StageDefinition> get(ResourceLocation stageId) {
        StageDefinition runtime = runtimeDefinitions.get(stageId);
        if (runtime != null) {
            return Optional.of(runtime);
        }
        return Optional.ofNullable(datapackDefinitions.get(stageId));
    }

    /** The definition from the datapacks alone, even while a script replaces it. */
    public synchronized Optional<StageDefinition> getDatapack(ResourceLocation stageId) {
        return Optional.ofNullable(datapackDefinitions.get(stageId));
    }

    public synchronized Set<ResourceLocation> stageIds() {
        Set<ResourceLocation> ids = new LinkedHashSet<>(datapackDefinitions.keySet());
        ids.addAll(runtimeDefinitions.keySet());
        return ids;
    }

    /** Whether the player owns none of the stages that list {@code id}, whatever their flags. */
    public boolean isLocked(ContentKind kind, @Nullable ResourceLocation id, Set<ResourceLocation> ownedStages) {
        return id != null && LockRules.isLocked(index().stages(kind).get(id), ownedStages);
    }

    /**
     * Whether some stage lists {@code id}. Most content is in none: ask this before reading a player's stages, which
     * another mod may own.
     */
    public boolean isListed(ContentKind kind, @Nullable ResourceLocation id) {
        return id != null && built.edges(kind).containsKey(id);
    }

    /** Whether {@code id} is locked and one of its stages enables {@code restriction}. */
    public boolean isRestricted(
            ContentKind kind,
            @Nullable ResourceLocation id,
            Set<ResourceLocation> ownedStages,
            Restriction restriction) {
        return id != null && isRestricted(built.edges(kind).get(id), ownedStages, restriction);
    }

    /**
     * Item restriction including the filled-bucket rule: a bucket counts as restricted while its fluid is.
     *
     * @param bucketFluidId fluid kind held by the item when it is a filled bucket, else {@code null}
     */
    public boolean isItemOrFluidBucketRestricted(
            ResourceLocation itemId,
            @Nullable ResourceLocation bucketFluidId,
            Set<ResourceLocation> ownedStages,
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
            Map<ResourceLocation, RestrictionFlags> edges,
            Set<ResourceLocation> ownedStages,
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

    private static Map<ResourceLocation, Set<ResourceLocation>> stageIndexFrom(
            Map<ResourceLocation, Map<ResourceLocation, RestrictionFlags>> edges
    ) {
        if (edges.isEmpty()) {
            return Map.of();
        }
        Map<ResourceLocation, Set<ResourceLocation>> out = new LinkedHashMap<>(edges.size());
        for (Map.Entry<ResourceLocation, Map<ResourceLocation, RestrictionFlags>> e : edges.entrySet()) {
            out.put(e.getKey(), Set.copyOf(e.getValue().keySet()));
        }
        return Collections.unmodifiableMap(out);
    }

    private static Map<ResourceLocation, Set<ResourceLocation>> flagIndexFrom(
            Map<ResourceLocation, Map<ResourceLocation, RestrictionFlags>> edges,
            Restriction restriction
    ) {
        if (edges.isEmpty()) {
            return Map.of();
        }
        Map<ResourceLocation, Set<ResourceLocation>> out = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, Map<ResourceLocation, RestrictionFlags>> e : edges.entrySet()) {
            LinkedHashSet<ResourceLocation> stages = new LinkedHashSet<>();
            for (Map.Entry<ResourceLocation, RestrictionFlags> edge : e.getValue().entrySet()) {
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

    private static Map<ResourceLocation, Map<ResourceLocation, RestrictionFlags>> freezeEdges(
            Map<ResourceLocation, Map<ResourceLocation, RestrictionFlags>> source
    ) {
        if (source.isEmpty()) {
            return Map.of();
        }
        Map<ResourceLocation, Map<ResourceLocation, RestrictionFlags>> copy = new LinkedHashMap<>(source.size());
        for (Map.Entry<ResourceLocation, Map<ResourceLocation, RestrictionFlags>> e : source.entrySet()) {
            copy.put(e.getKey(), Map.copyOf(e.getValue()));
        }
        return Collections.unmodifiableMap(copy);
    }
}
