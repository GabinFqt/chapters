package com.gabinx.chapters.logic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Finds what the lenient stage parser would drop without a word: keys it does not know, entries that are not ids and
 * flags that are not booleans. A key that starts with {@code _} is a comment. A list key with another shape is an error
 * for the whole file, because nothing in it can be read.
 */
public final class StageJsonCheck {
    private static final List<String> FLAGS =
            Arrays.stream(Restriction.values()).flatMap(restriction -> restriction.keys().stream()).toList();

    /** These three are public for the test that compares them with {@code schema/chapters-stage.schema.json}. */
    public static final Set<String> FILE_KEYS =
            with(listKeys(), ContentEntry.WHOLE_MOD_LIST, "restrictions", StageDefinition.REQUIRES, StageGrants.KEY,
                    StageDefinition.GLOBAL, "name", "hidden", "$schema");
    public static final Set<String> FLAG_KEYS = with(FLAGS, EntryOptions.LOOT_REPLACEMENT);
    public static final Set<String> ENTRY_KEYS = with(
            with(FLAG_KEYS, "id", "item", EntryOptions.WITH_STAGES), EntryOptions.COMPONENT_KEYS.toArray(String[]::new));

    private StageJsonCheck() {
    }

    private static Set<String> with(Collection<String> keys, String... more) {
        Set<String> all = new HashSet<>(keys);
        all.addAll(List.of(more));
        return Set.copyOf(all);
    }

    private static List<String> listKeys() {
        return Arrays.stream(ContentKind.values())
                .flatMap(kind -> Stream.of(kind.listKey(), kind.namespaceListKey(), kind.tagListKey()))
                .filter(Objects::nonNull)
                .toList();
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
        checkList(ContentEntry.WHOLE_MOD_LIST, ContentKind.ITEM, json, StageJsonCheck::isNamespace, problems);
        for (ContentKind kind : ContentKind.values()) {
            checkList(kind.listKey(), kind, json, entry -> isEntryOf(kind, entry), problems);
            if (kind.tagListKey() != null) {
                checkList(kind.tagListKey(), kind, json, entry -> isEntryOf(kind, ContentKind.asTag(entry)), problems);
            }
        }
        for (ContentKind kind : ContentKind.values()) {
            if (kind.namespaceListKey() != null) {
                checkList(kind.namespaceListKey(), kind, json, StageJsonCheck::isNamespace, problems);
            }
        }
        checkRules(json, problems);
        StageDisplay.check(json, problems);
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

    /** Checks the keys that say how a stage is had, and leaves the others alone. */
    private static void checkRules(JsonObject json, Consumer<String> problems) {
        checkStageIds("\"" + StageDefinition.REQUIRES + "\"", json.get(StageDefinition.REQUIRES), problems);
        StageGrants.check(json.get(StageGrants.KEY), problems);
        JsonElement global = json.get(StageDefinition.GLOBAL);
        if (global != null && !(global.isJsonPrimitive() && global.getAsJsonPrimitive().isBoolean())) {
            problems.accept("\"" + StageDefinition.GLOBAL + "\" must be true or false, found " + global + ", so it is ignored");
        }
    }

    /** Checks a list of stages, or {@code null}. Whether they exist is up to {@link StageRuleCheck}. */
    public static void checkStageIds(String where, JsonElement stages, Consumer<String> problems) {
        if (stages == null) {
            return;
        }
        if (!stages.isJsonArray()) {
            problems.accept(where + " must be a list of stages, found " + shapeOf(stages) + ", so it is ignored");
            return;
        }
        for (JsonElement stage : stages.getAsJsonArray()) {
            if (!stage.isJsonPrimitive() || !isId(stage.getAsString().trim())) {
                problems.accept(where + ": " + stage + " is not a valid stage id");
            }
        }
    }

    private static void checkList(
            String key, ContentKind kind, JsonObject file, Predicate<String> isValid, Consumer<String> problems) {
        JsonElement value = file.get(key);
        if (value == null) {
            return;
        }
        if (!value.isJsonArray()) {
            throw new JsonParseException("\"" + key + "\" must be a list, found " + shapeOf(value));
        }
        JsonArray list = value.getAsJsonArray();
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
            checkEntry(key, raw, isValid, problems);
            if (element.isJsonObject()) {
                checkEntryFlags(key + " '" + raw.trim() + "'", kind, element.getAsJsonObject(), problems);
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

    /** Checks one entry written for {@code kind}, without its script prefix. */
    public static void checkEntry(String where, String raw, ContentKind kind, Consumer<String> problems) {
        checkEntry(where, raw, entry -> isEntryOf(kind, entry), problems);
    }

    private static void checkEntry(
            String where, String raw, Predicate<String> isValid, Consumer<String> problems) {
        String entry = raw.trim();
        if (!isValid.test(entry)) {
            problems.accept(where + ": '" + entry + "' is not a valid id");
        }
    }

    /**
     * Id, or for the kinds that have groups {@code #tag} or {@code @mod}, or one of the three after a {@code !}. Among the
     * items also {@code mod:@} for a mod with everything in it.
     */
    private static boolean isEntryOf(ContentKind kind, String entry) {
        String wholeMod = kind == ContentKind.ITEM ? ContentEntry.wholeMod(entry) : null;
        if (wholeMod != null) {
            return isNamespace(wholeMod);
        }
        if (kind.hasGroups() && entry.startsWith("!")) {
            String left = entry.substring(1).trim();
            return !left.startsWith("!") && isEntryOf(kind, left);
        }
        if (kind.hasGroups() && entry.startsWith("@")) {
            return isNamespace(entry);
        }
        return isId(kind.hasGroups() && entry.startsWith("#") ? entry.substring(1).trim() : entry);
    }

    /** Mod id, with or without {@code @}. */
    private static boolean isNamespace(String entry) {
        String namespace = entry.startsWith("@") ? entry.substring(1).trim() : entry;
        return !namespace.isEmpty() && ResourceLocation.isValidNamespace(namespace);
    }

    private static boolean isId(String text) {
        return !text.isEmpty() && ResourceLocation.tryParse(text) != null;
    }

    /** Checks a {@code restrictions} object. */
    public static void checkFlags(String where, JsonObject json, Consumer<String> problems) {
        checkKeys(where + ": ", json, FLAG_KEYS, problems);
        checkFlagValues(where, json, problems);
    }

    /** Checks one entry written as an object: its id, then the same flags, and what only an entry can have. */
    public static void checkEntryFlags(String where, ContentKind kind, JsonObject json, Consumer<String> problems) {
        checkKeys(where + ": ", json, ENTRY_KEYS, problems);
        checkFlagValues(where, json, problems);
        checkStageIds(where + ": \"" + EntryOptions.WITH_STAGES + "\"", json.get(EntryOptions.WITH_STAGES), problems);
        if (json.has(EntryOptions.LOOT_REPLACEMENT) && kind != ContentKind.ITEM && kind != ContentKind.FLUID) {
            problems.accept(where + ": \"" + EntryOptions.LOOT_REPLACEMENT + "\" is for items and fluids, so it is ignored");
        }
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
        checkLootReplacement(where, json, problems);
    }

    private static void checkLootReplacement(String where, JsonObject json, Consumer<String> problems) {
        JsonElement value = json.get(EntryOptions.LOOT_REPLACEMENT);
        if (value == null) {
            return;
        }
        String key = where + ": \"" + EntryOptions.LOOT_REPLACEMENT + "\"";
        if (!value.isJsonPrimitive() || !isId(value.getAsString().trim())) {
            problems.accept(key + " must be the id of an item, found " + value + ", so it is ignored");
        } else if (EntryOptions.keepsLoot(json)) {
            problems.accept(key + " is ignored, because \"" + Restriction.LOOT.key() + "\" next to it is false");
        }
    }

    static String shapeOf(JsonElement element) {
        if (element.isJsonObject()) {
            return "an object";
        }
        if (element.isJsonArray()) {
            return "a list";
        }
        return element.toString();
    }
}
