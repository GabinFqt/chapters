package com.gabinx.chapters.logic;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The text of one stage file, changed line by line: what the {@code /chapters stage} commands and the importers write.
 * Everything it does not understand in a file it was given stays there.
 * <p>
 * Entries are named as in a script: {@code minecraft:stick}, {@code #c:ingots}, {@code @create}, {@code fluid:minecraft:lava},
 * {@code block:!minecraft:anvil}.
 */
public final class StageFile {
    /** The {@code $id} of {@code schema/chapters-stage.schema.json}, so that an editor checks the file. */
    public static final String SCHEMA =
            "https://raw.githubusercontent.com/GabinFqt/chapters/main/schema/chapters-stage.schema.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final List<String> FIRST_KEYS =
            List.of("$schema", "name", "hidden", StageDefinition.REQUIRES, "restrictions");

    private final JsonObject json;

    /**
     * One line of the file.
     *
     * @param text    as in the list of its kind, with {@code #}, {@code @} or {@code !}
     * @param options what an entry written as an object has next to its id, else empty
     */
    public record Entry(ContentKind kind, String text, JsonObject options) {
        /** As a script writes it, which also says the kind. */
        public String script() {
            return kind == ContentKind.ITEM ? text : kind.noun() + ":" + text;
        }
    }

    public StageFile() {
        json = new JsonObject();
        json.addProperty("$schema", SCHEMA);
    }

    private StageFile(JsonObject json) {
        this.json = json;
    }

    /** A file to change. {@code existing} itself stays as it is. */
    public static StageFile of(JsonObject existing) {
        StageFile file = new StageFile(existing.deepCopy());
        if (!existing.has("$schema")) {
            file.json.addProperty("$schema", SCHEMA);
        }
        return file;
    }

    /** A copy, in the order that a person would write. */
    public JsonObject json() {
        JsonObject ordered = new JsonObject();
        Set<String> keys = new LinkedHashSet<>(FIRST_KEYS);
        for (ContentKind kind : ContentKind.values()) {
            keys.addAll(listsOf(kind));
        }
        keys.addAll(json.keySet());
        for (String key : keys) {
            if (json.has(key)) {
                ordered.add(key, json.get(key).deepCopy());
            }
        }
        return ordered;
    }

    public String text() {
        return GSON.toJson(json()) + "\n";
    }

    public void name(String name) {
        json.addProperty("name", name);
    }

    public Set<ResourceLocation> requires() {
        Set<ResourceLocation> stages = new LinkedHashSet<>();
        if (json.get(StageDefinition.REQUIRES) instanceof JsonArray list) {
            for (JsonElement stage : list) {
                ResourceLocation id = stage.isJsonPrimitive() ? ResourceLocation.tryParse(stage.getAsString().trim()) : null;
                if (id != null) {
                    stages.add(id);
                }
            }
        }
        return stages;
    }

    /** @return whether that changed anything */
    public boolean require(ResourceLocation stage, boolean required) {
        Set<ResourceLocation> stages = requires();
        if (required ? !stages.add(stage) : !stages.remove(stage)) {
            return false;
        }
        JsonArray list = new JsonArray();
        stages.forEach(id -> list.add(id.toString()));
        setOrRemove(StageDefinition.REQUIRES, list);
        return true;
    }

    /** Every entry, kind by kind. One line of {@code namespaces} is an {@code @mod} here. */
    public List<Entry> entries() {
        List<Entry> entries = new ArrayList<>();
        for (ContentKind kind : ContentKind.values()) {
            for (String key : listsOf(kind)) {
                if (json.get(key) instanceof JsonArray list) {
                    for (JsonElement element : list) {
                        Entry entry = read(kind, key, element);
                        if (entry != null) {
                            entries.add(entry);
                        }
                    }
                }
            }
        }
        return entries;
    }

    public List<Entry> find(String script) {
        ContentKind kind = ContentKind.ofScriptEntry(script);
        String text = normalized(kind, kind.withoutPrefix(script));
        return entries().stream().filter(entry -> entry.kind() == kind && entry.text().equals(text)).toList();
    }

    /**
     * @param options flags, {@code withStages} or components of this entry, may be empty
     * @return whether it was added: not when the file already has this line for the same stacks
     */
    public boolean add(ContentKind kind, String text, JsonObject options) {
        String normal = normalized(kind, text);
        for (Entry entry : entries()) {
            if (entry.kind() == kind && entry.text().equals(normal) && sameStacks(entry.options(), options)) {
                return false;
            }
        }
        boolean inTagList = kind.tagListKey() != null && (normal.startsWith("#") || normal.startsWith("!#"));
        String key = inTagList ? kind.tagListKey() : kind.listKey();
        if (!(json.get(key) instanceof JsonArray)) {
            json.add(key, new JsonArray());
        }
        json.getAsJsonArray(key).add(write(inTagList ? normal.replaceFirst("#", "") : normal, options));
        return true;
    }

    /** @return how many lines went */
    public int remove(String script) {
        return change(script, element -> null);
    }

    /**
     * Sets one flag of an entry. The entry says nothing about it when that is what the stage says already.
     *
     * @return how many lines have this entry
     */
    public int flag(String script, Restriction flag, boolean on) {
        boolean inherited = stageFlags().allows(flag);
        return change(script, element -> {
            JsonObject entry = element.isJsonObject() ? element.getAsJsonObject().deepCopy() : new JsonObject();
            if (element.isJsonPrimitive()) {
                entry.addProperty("id", element.getAsString().trim());
            }
            set(entry, flag, on, inherited);
            boolean plain = entry.size() == 1 && entry.has("id");
            return plain ? entry.get("id") : entry;
        });
    }

    /** Sets one flag of the whole stage. */
    public void flagStage(Restriction flag, boolean on) {
        JsonObject flags = json.get("restrictions") instanceof JsonObject given ? given : new JsonObject();
        set(flags, flag, on, flag.isOnByDefault());
        setOrRemove("restrictions", flags);
    }

    private RestrictionFlags stageFlags() {
        return json.get("restrictions") instanceof JsonObject flags ? RestrictionFlags.fromJson(flags) : RestrictionFlags.ALL;
    }

    private static void set(JsonObject flags, Restriction flag, boolean on, boolean inherited) {
        flag.keys().forEach(flags::remove);
        if (on != inherited) {
            flags.addProperty(flag.key(), on);
        }
    }

    private interface Change {
        /** @return what the line becomes, {@code null} for nothing */
        @Nullable
        JsonElement apply(JsonElement line);
    }

    private int change(String script, Change change) {
        ContentKind kind = ContentKind.ofScriptEntry(script);
        String text = normalized(kind, kind.withoutPrefix(script));
        int found = 0;
        for (String key : listsOf(kind)) {
            if (!(json.get(key) instanceof JsonArray list)) {
                continue;
            }
            JsonArray next = new JsonArray();
            for (JsonElement element : list) {
                Entry entry = read(kind, key, element);
                if (entry == null || !entry.text().equals(text)) {
                    next.add(element);
                    continue;
                }
                found++;
                JsonElement changed = change.apply(element);
                if (changed != null) {
                    next.add(changed);
                }
            }
            setOrRemove(key, next);
        }
        return found;
    }

    private void setOrRemove(String key, JsonElement value) {
        if (value instanceof JsonArray list ? list.isEmpty() : value.getAsJsonObject().isEmpty()) {
            json.remove(key);
        } else {
            json.add(key, value);
        }
    }

    private static List<String> listsOf(ContentKind kind) {
        return Arrays.asList(kind.namespaceListKey(), kind.listKey(), kind.tagListKey()).stream()
                .filter(Objects::nonNull)
                .toList();
    }

    @Nullable
    private static Entry read(ContentKind kind, String key, JsonElement element) {
        JsonObject options = new JsonObject();
        JsonElement id = element;
        if (element.isJsonObject()) {
            options = element.getAsJsonObject().deepCopy();
            JsonElement old = options.remove("item");
            id = options.remove("id");
            id = id == null ? old : id;
        }
        if (id == null || !id.isJsonPrimitive()) {
            return null;
        }
        String raw = id.getAsString().trim();
        if (key.equals(kind.namespaceListKey())) {
            raw = raw.startsWith("@") ? raw : "@" + raw;
        } else if (key.equals(kind.tagListKey())) {
            raw = ContentKind.asTag(raw);
        }
        return new Entry(kind, normalized(kind, raw), options);
    }

    private static JsonElement write(String text, JsonObject options) {
        JsonObject entry = new JsonObject();
        entry.addProperty("id", text);
        options.asMap().forEach((key, value) -> entry.add(key, value.deepCopy()));
        return options.isEmpty() ? entry.get("id") : entry;
    }

    /** Without spaces, and with the namespace that the game would add. */
    private static String normalized(ContentKind kind, String raw) {
        String text = raw.trim();
        if (kind.hasGroups()) {
            if (text.startsWith("@")) {
                return "@" + text.substring(1).trim();
            }
            for (String mark : List.of("!", "#")) {
                if (text.startsWith(mark)) {
                    return mark + normalized(kind, text.substring(1));
                }
            }
        }
        ResourceLocation id = text.isEmpty() ? null : ResourceLocation.tryParse(text);
        return id == null ? text : id.toString();
    }

    private static boolean sameStacks(JsonObject one, JsonObject other) {
        Predicate<String> same = key -> Objects.equals(one.get(key), other.get(key));
        return EntryOptions.COMPONENT_KEYS.stream().allMatch(same);
    }
}
