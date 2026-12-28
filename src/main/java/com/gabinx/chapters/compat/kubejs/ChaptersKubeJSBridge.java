package com.gabinx.chapters.compat.kubejs;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.RestrictionFlags;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.gabinx.chapters.logic.StageProblems;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageDisplay;
import com.gabinx.chapters.stage.StageManager;
import com.gabinx.chapters.message.StageNames;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class ChaptersKubeJSBridge {
    private static final Gson GSON = new Gson();
    private static final Map<ResourceLocation, List<Object>> RAW = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, RestrictionFlags> STAGE_DEFAULTS = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, StageDisplay> DISPLAYS = new ConcurrentHashMap<>();
    /** Stages defined while the server scripts themselves were running, so the next load defines them again. */
    private static final Set<ResourceLocation> FROM_SCRIPT_BODY = ConcurrentHashMap.newKeySet();
    /** What {@link #FROM_SCRIPT_BODY} held before the load in progress, or {@code null} between loads. */
    @Nullable
    private static volatile Set<ResourceLocation> previousScriptBody;
    private static volatile boolean flushScheduled;

    private ChaptersKubeJSBridge() {
    }

    public static void defineStage(ResourceLocation id, Collection<?> entries) {
        defineStage(id, entries, RestrictionFlags.ALL);
    }

    public static void defineStage(ResourceLocation id, Collection<?> entries, RestrictionFlags defaults) {
        defineStage(id, entries, defaults, StageDisplay.DEFAULT);
    }

    public static void defineStage(
            ResourceLocation id, Collection<?> entries, RestrictionFlags defaults, StageDisplay display) {
        RAW.put(id, new ArrayList<>(entries));
        DISPLAYS.put(id, display);
        if (defaults == null || defaults.equals(RestrictionFlags.ALL)) {
            STAGE_DEFAULTS.remove(id);
        } else {
            STAGE_DEFAULTS.put(id, defaults);
        }
        if (previousScriptBody != null) {
            FROM_SCRIPT_BODY.add(id);
        } else {
            FROM_SCRIPT_BODY.remove(id);
        }
        flushScheduled = true;
    }

    /** Whether a script defines this stage, also before the end of the tick, when the lock checks learn about it. */
    public static boolean defines(ResourceLocation id) {
        return RAW.containsKey(id);
    }

    /** Called before the server scripts are loaded, at start and on every reload. */
    public static void onServerScriptsLoading() {
        previousScriptBody = Set.copyOf(FROM_SCRIPT_BODY);
        FROM_SCRIPT_BODY.clear();
    }

    /**
     * Drops the stages that the script bodies no longer define. Stages from an event such as
     * {@code ServerEvents.loaded} stay: KubeJS fires it once per server start, so nothing would define them again.
     *
     * @param scriptsFailed keeps the missing stages, so that a script error does not open their locks
     */
    public static void onServerScriptsLoaded(boolean scriptsFailed) {
        Set<ResourceLocation> previous = previousScriptBody;
        previousScriptBody = null;
        if (previous == null) {
            return;
        }
        for (ResourceLocation id : previous) {
            if (FROM_SCRIPT_BODY.contains(id) || !RAW.containsKey(id)) {
                continue;
            }
            if (scriptsFailed) {
                FROM_SCRIPT_BODY.add(id);
                Chapters.LOGGER.warn("Keeping stage {}: a server script failed to load", id);
            } else {
                clearStage(id);
            }
        }
    }

    /** The next world, or the same one opened again, loads the scripts and fires {@code ServerEvents.loaded} anew. */
    public static void forgetServer() {
        RAW.clear();
        DISPLAYS.clear();
        STAGE_DEFAULTS.clear();
        FROM_SCRIPT_BODY.clear();
        previousScriptBody = null;
        flushScheduled = false;
    }

    public static void clearStage(ResourceLocation id) {
        RAW.remove(id);
        DISPLAYS.remove(id);
        FROM_SCRIPT_BODY.remove(id);
        STAGE_DEFAULTS.remove(id);
        flushScheduled = true;
    }

    /**
     * Flushes deferred stage definitions once per server tick so scripts can call {@link #defineStage} many times in one
     * {@code ServerEvents.loaded} callback without rebuilding indices repeatedly.
     */
    public static void onServerTickPost(ServerTickEvent.Post event) {
        StageManager.RuntimeStages scheduled = takeScheduled();
        if (scheduled != null) {
            StageManager.get().setRuntimeDefinitions(scheduled.definitions(), scheduled.problems());
            StageNames.sendChanges(event.getServer());
        }
    }

    /**
     * The stages of the scripts when they changed since the last call, else {@code null}. A {@code /reload} takes them
     * together with the datapack stages, so the tick that follows has nothing left to send.
     */
    @Nullable
    public static StageManager.RuntimeStages takeScheduled() {
        if (!flushScheduled) {
            return null;
        }
        flushScheduled = false;
        var defs = new ArrayList<StageDefinition>();
        var problems = new StageProblems();
        for (var entry : RAW.entrySet()) {
            ResourceLocation id = entry.getKey();
            RestrictionFlags defaults = STAGE_DEFAULTS.getOrDefault(id, RestrictionFlags.ALL);
            defs.add(buildDefinition(id, entry.getValue(), defaults, problems.forStage(id)));
        }
        return new StageManager.RuntimeStages(defs, problems);
    }

    private static StageDefinition buildDefinition(
            ResourceLocation id, Collection<?> entries, RestrictionFlags defaults, Consumer<String> problems) {
        var definition = new StageDefinition.Builder(id).display(DISPLAYS.getOrDefault(id, StageDisplay.DEFAULT));
        for (Object lock : entries) {
            if (lock == null) {
                continue;
            }
            String raw;
            RestrictionFlags flags = defaults;
            if (lock instanceof Map<?, ?> map) {
                JsonObject obj = GSON.toJsonTree(map).getAsJsonObject();
                JsonElement idEl = obj.has("id") ? obj.get("id") : obj.get("item");
                if (idEl == null || !idEl.isJsonPrimitive()) {
                    problems.accept("entry " + obj + " has no id");
                    continue;
                }
                raw = idEl.getAsString();
                StageJsonCheck.checkEntryFlags("'" + raw + "'", obj, problems);
                flags = defaults.withOverrides(obj);
            } else {
                raw = lock.toString();
            }
            if (raw == null) {
                continue;
            }

            ContentKind kind = ContentKind.ofScriptEntry(raw);
            String entry = kind.withoutPrefix(raw);
            StageJsonCheck.checkEntry(kind == ContentKind.ITEM ? kind.listKey() : kind.noun(), entry, kind, problems);
            definition.add(kind, entry, flags);
        }
        return definition.build();
    }
}
