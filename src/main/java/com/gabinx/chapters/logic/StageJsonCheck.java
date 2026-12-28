package com.gabinx.chapters.logic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.resources.ResourceLocation;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Finds what the lenient stage parser would drop without a word: keys it does not know, entries that are not ids and
 * flags that are not booleans. A key that starts with {@code _} is a comment. A list key with another shape is an error for the whole file, because nothing in it can be read.
 */
public final class StageJsonCheck {
    /** What an entry may look like in a given list. */
    public enum EntryKind {
        /** Id, {@code #tag} or {@code @mod}. */
        CONTENT,
        /** Plain id. */
        ID,
        /** Mod id, with or without {@code @}. */
        NAMESPACE
    }

    private static final Map<String, EntryKind> LISTS = lists();

    /** The flag keys are the names of the record fields, so a new flag is checked without a change here. */
    private static final List<String> FLAGS =
            Arrays.stream(RestrictionFlags.class.getRecordComponents()).map(RecordComponent::getName).toList();

    private static final Set<String> FILE_KEYS = with(LISTS.keySet(), "restrictions");
    private static final Set<String> FLAG_KEYS = Set.copyOf(FLAGS);
    private static final Set<String> ENTRY_KEYS = with(FLAGS, "id", "item");

    private StageJsonCheck() {
    }

    private static Set<String> with(Collection<String> keys, String... more) {
        Set<String> all = new HashSet<>(keys);
        all.addAll(List.of(more));
        return Set.copyOf(all);
    }

    private static Map<String, EntryKind> lists() {
        Map<String, EntryKind> lists = new LinkedHashMap<>();
        lists.put("items", EntryKind.CONTENT);
        lists.put("fluids", EntryKind.CONTENT);
        lists.put("chemicals", EntryKind.CONTENT);
        lists.put("recipes", EntryKind.ID);
        lists.put("dimensions", EntryKind.CONTENT);
        lists.put("namespaces", EntryKind.NAMESPACE);
        lists.put("fluid_namespaces", EntryKind.NAMESPACE);
        lists.put("chemical_namespaces", EntryKind.NAMESPACE);
        return lists;
    }

    /**
     * @throws JsonParseException naming the key, when the file cannot be read as a stage at all
     */
    public static void check(JsonElement file, Consumer<String> problems) {
        if (!file.isJsonObject()) {
            throw new JsonParseException("the file must be an object, found " + shapeOf(file));
        }
        JsonObject json = file.getAsJsonObject();
        checkKeys("", json, FILE_KEYS, problems);
        LISTS.forEach((key, kind) -> {
            JsonElement value = json.get(key);
            if (value == null) {
                return;
            }
            if (!value.isJsonArray()) {
                throw new JsonParseException("\"" + key + "\" must be a list, found " + shapeOf(value));
            }
            checkList(key, value.getAsJsonArray(), kind, problems);
        });
        JsonElement restrictions = json.get("restrictions");
        if (restrictions == null) {
            return;
        }
        if (restrictions.isJsonObject()) {
            checkFlags("restrictions", restrictions.getAsJsonObject(), problems);
        } else {
            problems.accept("\"restrictions\" must be an object, found " + shapeOf(restrictions) + ", so it is ignored");
        }
    }

    private static void checkList(String key, JsonArray list, EntryKind kind, Consumer<String> problems) {
        for (int i = 0; i < list.size(); i++) {
            JsonElement element = list.get(i);
            String raw = null;
            if (element.isJsonPrimitive()) {
                raw = element.getAsString();
            } else if (element.isJsonObject()) {
                raw = idOf(element.getAsJsonObject());
            }
            if (raw == null || raw.isBlank()) {
                problems.accept(key + ": entry " + (i + 1) + " has no id");
                continue;
            }
            checkEntry(key, raw, kind, problems);
            if (element.isJsonObject()) {
                checkEntryFlags(key + " '" + raw.trim() + "'", element.getAsJsonObject(), problems);
            }
        }
    }

    private static String idOf(JsonObject entry) {
        for (String key : List.of("id", "item")) {
            if (entry.has(key) && entry.get(key).isJsonPrimitive()) {
                return entry.get(key).getAsString();
            }
        }
        return null;
    }

    public static void checkEntry(String where, String raw, EntryKind kind, Consumer<String> problems) {
        String entry = raw.trim();
        boolean valid;
        if (kind == EntryKind.NAMESPACE || (kind == EntryKind.CONTENT && entry.startsWith("@"))) {
            String namespace = entry.startsWith("@") ? entry.substring(1).trim() : entry;
            valid = !namespace.isEmpty() && ResourceLocation.isValidNamespace(namespace);
        } else if (kind == EntryKind.CONTENT && entry.startsWith("#")) {
            valid = isId(entry.substring(1).trim());
        } else {
            valid = isId(entry);
        }
        if (!valid) {
            problems.accept(where + ": '" + entry + "' is not a valid id");
        }
    }

    private static boolean isId(String text) {
        return !text.isEmpty() && ResourceLocation.tryParse(text) != null;
    }

    /** Checks a {@code restrictions} object. */
    public static void checkFlags(String where, JsonObject json, Consumer<String> problems) {
        checkKeys(where + ": ", json, FLAG_KEYS, problems);
        checkFlagValues(where, json, problems);
    }

    /** Checks one entry written as an object: its id, then the same flags. */
    public static void checkEntryFlags(String where, JsonObject json, Consumer<String> problems) {
        checkKeys(where + ": ", json, ENTRY_KEYS, problems);
        checkFlagValues(where, json, problems);
    }

    private static void checkKeys(String prefix, JsonObject json, Set<String> known, Consumer<String> problems) {
        for (String key : json.keySet()) {
            if (!known.contains(key) && !key.startsWith("_")) {
                problems.accept(prefix + "unknown key \"" + key + "\", so it is ignored");
            }
        }
    }

    private static void checkFlagValues(String where, JsonObject json, Consumer<String> problems) {
        for (String flag : FLAGS) {
            JsonElement value = json.get(flag);
            if (value != null && !(value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean())) {
                problems.accept(where + ": \"" + flag + "\" must be true or false, found " + value + ", so it is ignored");
            }
        }
    }

    private static String shapeOf(JsonElement element) {
        if (element.isJsonObject()) {
            return "an object";
        }
        if (element.isJsonArray()) {
            return "a list";
        }
        return element.toString();
    }
}
