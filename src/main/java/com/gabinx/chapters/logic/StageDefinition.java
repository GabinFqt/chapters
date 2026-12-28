package com.gabinx.chapters.logic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;

/** What one stage locks, kind by kind, as written: tags and namespaces are not resolved here. */
public record StageDefinition(ResourceLocation id, Map<ContentKind, ContentEntries> content, StageDisplay display) {
    public StageDefinition {
        Objects.requireNonNull(id, "id");
        Map<ContentKind, ContentEntries> copy = new EnumMap<>(ContentKind.class);
        content.forEach((kind, entries) -> copy.put(kind, entries.frozen()));
        content = Collections.unmodifiableMap(copy);
    }

    public StageDefinition(ResourceLocation id, Map<ContentKind, ContentEntries> content) {
        this(id, content, StageDisplay.DEFAULT);
    }

    /** The entries of one kind, empty when the stage has none. */
    public ContentEntries entries(ContentKind kind) {
        return content.getOrDefault(kind, ContentEntries.NONE);
    }

    public static StageDefinition fromJson(ResourceLocation id, JsonObject json) {
        RestrictionFlags stageDefaults = RestrictionFlags.ALL;
        if (json.has("restrictions") && json.get("restrictions").isJsonObject()) {
            stageDefaults = RestrictionFlags.fromJson(json.getAsJsonObject("restrictions"));
        }
        Builder builder = new Builder(id).display(StageDisplay.fromJson(json));
        for (ContentKind kind : ContentKind.values()) {
            if (kind.namespaceListKey() != null) {
                forEachEntry(json.getAsJsonArray(kind.namespaceListKey()), stageDefaults,
                        (raw, flags) -> builder.addNamespace(kind, raw, flags));
            }
        }
        for (ContentKind kind : ContentKind.values()) {
            forEachEntry(json.getAsJsonArray(kind.listKey()), stageDefaults,
                    (raw, flags) -> builder.add(kind, raw, flags));
        }
        return builder.build();
    }

    /**
     * An entry is a string or an object {@code {"id":"…", "hideInViewers":false, …}}. Others are skipped here and
     * reported by {@link StageJsonCheck}.
     */
    private static void forEachEntry(
            JsonArray list, RestrictionFlags stageDefaults, BiConsumer<String, RestrictionFlags> out) {
        if (list == null) {
            return;
        }
        for (JsonElement element : list) {
            if (element.isJsonPrimitive()) {
                out.accept(element.getAsString(), stageDefaults);
            } else if (element.isJsonObject()) {
                JsonObject entry = element.getAsJsonObject();
                JsonElement raw = isPrimitive(entry.get("id")) ? entry.get("id") : entry.get("item");
                if (isPrimitive(raw)) {
                    out.accept(raw.getAsString(), stageDefaults.withOverrides(entry));
                }
            }
        }
    }

    private static boolean isPrimitive(JsonElement element) {
        return element != null && element.isJsonPrimitive();
    }

    /**
     * Still and flowing variants ({@code minecraft:water} vs {@code minecraft:flowing_water}, NeoForge
     * {@code minecraft:milk} vs {@code minecraft:flowing_milk}) share one logical fluid for stages; match on the
     * source fluid id like filled buckets do.
     */
    public static ResourceLocation fluidKindRegistryKey(Fluid fluid) {
        if (fluid instanceof FlowingFluid flowing) {
            return BuiltInRegistries.FLUID.getKey(flowing.getSource());
        }
        return BuiltInRegistries.FLUID.getKey(fluid);
    }

    /** Collects the entries of a stage file or script. An entry that is not a valid id is skipped. */
    public static final class Builder {
        private final ResourceLocation id;
        private final Map<ContentKind, ContentEntries> content = new EnumMap<>(ContentKind.class);
        private StageDisplay display = StageDisplay.DEFAULT;

        public Builder(ResourceLocation id) {
            this.id = id;
        }

        public Builder display(StageDisplay next) {
            display = next;
            return this;
        }

        /** Adds an id, or for the kinds that have groups a {@code #tag} or a whole {@code @mod}. */
        public void add(ContentKind kind, String raw, RestrictionFlags flags) {
            String entry = raw.trim();
            if (kind.hasGroups() && entry.startsWith("@")) {
                addNamespace(kind, entry.substring(1), flags);
            } else if (kind.hasGroups() && entry.startsWith("#")) {
                addId(entries(kind).tags(), entry.substring(1).trim(), flags);
            } else if (!entry.isEmpty()) {
                addId(entries(kind).ids(), entry, flags);
            }
        }

        /** Adds everything of a mod, with or without {@code @}. For items this covers the kinds that follow them. */
        private void addNamespace(ContentKind kind, String raw, RestrictionFlags flags) {
            String namespace = raw.trim();
            if (namespace.startsWith("@")) {
                namespace = namespace.substring(1).trim();
            }
            if (namespace.isEmpty() || !ResourceLocation.isValidNamespace(namespace)) {
                return;
            }
            for (ContentKind covered : ContentKind.values()) {
                if (covered == kind || kind == ContentKind.ITEM && covered.followsItemNamespaces()) {
                    entries(covered).namespaces().merge(namespace, flags, RestrictionFlags::or);
                }
            }
        }

        private static void addId(Map<ResourceLocation, RestrictionFlags> out, String raw, RestrictionFlags flags) {
            ResourceLocation id = ResourceLocation.tryParse(raw);
            if (id != null) {
                out.merge(id, flags, RestrictionFlags::or);
            }
        }

        private ContentEntries entries(ContentKind kind) {
            return content.computeIfAbsent(kind, k -> ContentEntries.mutable());
        }

        public StageDefinition build() {
            return new StageDefinition(id, content, display);
        }
    }
}
