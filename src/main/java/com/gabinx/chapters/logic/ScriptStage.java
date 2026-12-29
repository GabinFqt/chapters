package com.gabinx.chapters.logic;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A stage as a script writes it: one list for every kind, with a prefix in front of each entry, and the options of the
 * whole stage in one object. {@link #toFile} makes of it what a stage file would hold, so that both are checked, read and
 * kept in the same way.
 */
public final class ScriptStage {
    private static final Gson GSON = new Gson();
    /** What a stage file has next to its {@code restrictions}, and a script among them. */
    private static final List<String> OF_THE_STAGE =
            List.of(
            StageDefinition.REQUIRES, StageGrants.KEY, StageDefinition.GLOBAL, StageDisplay.NAME, StageDisplay.HIDDEN);

    private ScriptStage() {
    }

    /**
     * @param entries strings, or maps with an {@code id}. A script can put any object there, so this can throw anything
     * @param options the third argument of {@code defineStage}, or {@code null}
     */
    public static JsonObject toFile(
            Collection<?> entries, @Nullable JsonObject options, Consumer<String> problems) {
        JsonObject file = new JsonObject();
        if (options != null) {
            JsonObject restrictions = options.deepCopy();
            for (String key : OF_THE_STAGE) {
                if (restrictions.has(key)) {
                    file.add(key, restrictions.remove(key));
                }
            }
            file.add("restrictions", restrictions);
        }
        for (Object entry : entries) {
            if (entry instanceof Map<?, ?> map) {
                addObject(file, GSON.toJsonTree(map).getAsJsonObject(), problems);
            } else if (entry != null) {
                String raw = entry.toString();
                ContentKind kind = ContentKind.ofScriptEntry(raw);
                listOf(file, kind).add(kind.withoutPrefix(raw));
            }
        }
        return file;
    }

    private static void addObject(JsonObject file, JsonObject entry, Consumer<String> problems) {
        JsonElement id = entry.has("id") ? entry.get("id") : entry.get("item");
        if (id == null || !id.isJsonPrimitive()) {
            // Said here: its place in the list of the file is not the one that it has in the script.
            problems.accept("entry " + entry + " has no id");
            return;
        }
        String raw = id.getAsString();
        ContentKind kind = ContentKind.ofScriptEntry(raw);
        entry.remove("item");
        entry.addProperty("id", kind.withoutPrefix(raw));
        listOf(file, kind).add(entry);
    }

    private static JsonArray listOf(JsonObject file, ContentKind kind) {
        if (!file.has(kind.listKey())) {
            file.add(kind.listKey(), new JsonArray());
        }
        return file.getAsJsonArray(kind.listKey());
    }
}
