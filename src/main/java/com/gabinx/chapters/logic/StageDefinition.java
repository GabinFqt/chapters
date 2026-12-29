package com.gabinx.chapters.logic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * What one stage locks, kind by kind, as written: tags and namespaces are not resolved here.
 *
 * @param requires stages a player must have before this one can be granted
 * @param grants   what gives it without a quest mod
 * @param global   whether it belongs to the server: once somebody has it, everybody has
 */
public record StageDefinition(
        ResourceLocation id,
        Map<ContentKind, ContentEntries> content,
        StageDisplay display,
        Set<ResourceLocation> requires,
        StageGrants grants,
        boolean global) {
    public static final String REQUIRES = "requires";
    public static final String GLOBAL = "global";
    /** How a stage is had, next to what it locks. A script writes these among the flags. */
    private static final List<String> RULES = List.of(REQUIRES, StageGrants.KEY, GLOBAL);

    public StageDefinition {
        Objects.requireNonNull(id, "id");
        content = Collections.unmodifiableMap(new LinkedHashMap<>(content));
        requires = Collections.unmodifiableSet(new LinkedHashSet<>(requires));
    }

    public StageDefinition(ResourceLocation id, Map<ContentKind, ContentEntries> content) {
        this(id, content, StageDisplay.DEFAULT, Set.of(), StageGrants.NONE, false);
    }

    /** The entries of one kind, empty when the stage has none. */
    public ContentEntries entries(ContentKind kind) {
        return content.getOrDefault(kind, ContentEntries.NONE);
    }

    public static StageDefinition fromJson(ResourceLocation id, JsonObject json) {
        EntryOptions stageDefaults = json.get("restrictions") instanceof JsonObject restrictions
                ? EntryOptions.ofStage(restrictions)
                : EntryOptions.DEFAULT;
        Builder builder = new Builder(id).display(StageDisplay.fromJson(json)).rules(json);
        forEachEntry(json.getAsJsonArray(ContentEntry.WHOLE_MOD_LIST), stageDefaults, builder::addWholeMod);
        for (ContentKind kind : ContentKind.values()) {
            if (kind.namespaceListKey() != null) {
                forEachEntry(json.getAsJsonArray(kind.namespaceListKey()), stageDefaults,
                        (raw, options) -> builder.addNamespace(kind, raw, options));
            }
        }
        for (ContentKind kind : ContentKind.values()) {
            forEachEntry(json.getAsJsonArray(kind.listKey()), stageDefaults,
                    (raw, options) -> builder.add(kind, raw, options));
            if (kind.tagListKey() != null) {
                forEachEntry(json.getAsJsonArray(kind.tagListKey()), stageDefaults,
                        (raw, options) -> builder.add(kind, ContentKind.asTag(raw), options));
            }
        }
        return builder.build();
    }

    /** Takes {@link #RULES} out of what a script writes among the flags. */
    public static JsonObject takeRules(JsonObject flags) {
        JsonObject rules = new JsonObject();
        for (String key : RULES) {
            if (flags.has(key)) {
                rules.add(key, flags.remove(key));
            }
        }
        return rules;
    }

    /**
     * An entry is a string or an object {@code {"id":"…", "hideInViewers":false, …}}. Others are skipped here and
     * reported by {@link StageJsonCheck}.
     */
    private static void forEachEntry(
            JsonArray list, EntryOptions stageDefaults, BiConsumer<String, EntryOptions> out) {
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
                    out.accept(raw.getAsString(), EntryOptions.fromJson(stageDefaults, entry));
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
        private final Map<ContentKind, Lists> content = new LinkedHashMap<>();
        private final Set<ResourceLocation> requires = new LinkedHashSet<>();
        private StageDisplay display = StageDisplay.DEFAULT;
        private StageGrants grants = StageGrants.NONE;
        private boolean global;

        private record Lists(List<ContentEntry> listed, List<ContentEntry> excluded) {
        }

        public Builder(ResourceLocation id) {
            this.id = id;
        }

        public Builder display(StageDisplay next) {
            display = next;
            return this;
        }

        /** Reads {@link #RULES}, of which any can be missing. What is wrong is reported by {@link StageJsonCheck}. */
        public Builder rules(JsonObject json) {
            grants = StageGrants.fromJson(json.get(StageGrants.KEY));
            global = json.get(GLOBAL) instanceof JsonPrimitive value && value.isBoolean() && value.getAsBoolean();
            if (json.get(REQUIRES) instanceof JsonArray list) {
                for (JsonElement stage : list) {
                    ResourceLocation required =
                            stage.isJsonPrimitive() ? ResourceLocation.tryParse(stage.getAsString().trim()) : null;
                    if (required != null) {
                        requires.add(required);
                    }
                }
            }
            return this;
        }

        public void add(ContentKind kind, String raw, RestrictionFlags flags) {
            add(kind, raw, EntryOptions.of(flags));
        }

        /**
         * Adds an id, or for the kinds that have groups a {@code #tag} or a whole {@code @mod}. There, a {@code !} in
         * front takes the content out of the groups of the same kind. Among the items, {@code mod:@} is for every kind.
         */
        public void add(ContentKind kind, String raw, EntryOptions options) {
            String entry = raw.trim();
            String wholeMod = kind == ContentKind.ITEM ? ContentEntry.wholeMod(entry) : null;
            if (wholeMod != null) {
                addWholeMod(wholeMod, options);
            } else if (kind.hasGroups() && entry.startsWith("!")) {
                String left = entry.substring(1).trim();
                if (left.startsWith("@")) {
                    String namespace = namespaceOf(left);
                    if (namespace != null) {
                        lists(kind).excluded.add(new ContentEntry(ContentEntry.Selector.MOD, null, namespace, options));
                    }
                } else {
                    addId(lists(kind).excluded, left, options);
                }
            } else if (kind.hasGroups() && entry.startsWith("@")) {
                addNamespace(kind, entry, options);
            } else if (kind.hasGroups() || !entry.startsWith("#")) {
                addId(lists(kind).listed, entry, options);
            }
        }

        /** Adds everything of a mod, with or without {@code @}. For items this covers the kinds that follow them. */
        private void addNamespace(ContentKind kind, String raw, EntryOptions options) {
            String namespace = namespaceOf(raw);
            if (namespace == null) {
                return;
            }
            ContentEntry entry = new ContentEntry(ContentEntry.Selector.MOD, null, namespace, options);
            for (ContentKind covered : ContentKind.values()) {
                // Components only say something about items.
                boolean follows = kind == ContentKind.ITEM && covered.followsItemNamespaces() && options.components() == null;
                if (covered == kind || follows) {
                    lists(covered).listed.add(entry);
                }
            }
        }

        /** Adds what a mod has of every kind, those of other mods too. A kind without groups only takes ids. */
        private void addWholeMod(String raw, EntryOptions options) {
            String namespace = namespaceOf(raw);
            if (namespace == null) {
                return;
            }
            ContentEntry entry = new ContentEntry(ContentEntry.Selector.WHOLE_MOD, null, namespace, options);
            for (ContentKind kind : ContentKind.values()) {
                // Components only say something about items.
                if (kind.hasGroups() && (kind == ContentKind.ITEM || options.components() == null)) {
                    lists(kind).listed.add(entry);
                }
            }
        }

        private static String namespaceOf(String raw) {
            String entry = raw.trim();
            String namespace = entry.startsWith("@") ? entry.substring(1).trim() : entry;
            return namespace.isEmpty() || !ResourceLocation.isValidNamespace(namespace) ? null : namespace;
        }

        private static void addId(List<ContentEntry> out, String entry, EntryOptions options) {
            boolean tag = entry.startsWith("#");
            String raw = tag ? entry.substring(1).trim() : entry;
            ResourceLocation id = raw.isEmpty() ? null : ResourceLocation.tryParse(raw);
            if (id != null) {
                out.add(new ContentEntry(tag ? ContentEntry.Selector.TAG : ContentEntry.Selector.ID, id, null, options));
            }
        }

        private Lists lists(ContentKind kind) {
            return content.computeIfAbsent(kind, k -> new Lists(new ArrayList<>(), new ArrayList<>()));
        }

        public StageDefinition build() {
            Map<ContentKind, ContentEntries> entries = new LinkedHashMap<>();
            content.forEach((kind, lists) -> {
                if (!lists.listed.isEmpty() || !lists.excluded.isEmpty()) {
                    entries.put(kind, new ContentEntries(lists.listed, lists.excluded));
                }
            });
            return new StageDefinition(id, entries, display, requires, grants, global);
        }
    }
}
