package com.gabinx.chapters.compat.kubejs;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.EntryOptions;
import com.gabinx.chapters.logic.RestrictionFlags;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageDisplay;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.gabinx.chapters.logic.StageProblems;
import com.gabinx.chapters.message.StageNames;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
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
    private static final ServerState.Part<Scripted> SCRIPTED = ServerState.part(Scripted::new);

    /** The stages that the scripts of one server define. */
    private static final class Scripted {
        final Map<ResourceLocation, Raw> stages = new ConcurrentHashMap<>();
        /** Stages defined while the server scripts themselves were running, so the next load defines them again. */
        final Set<ResourceLocation> fromScriptBody = ConcurrentHashMap.newKeySet();
        /** What {@link #fromScriptBody} held before the load in progress, or {@code null} between loads. */
        @Nullable
        volatile Set<ResourceLocation> previousScriptBody;
        volatile boolean flushScheduled;
    }

    /** One stage as the script wrote it. */
    private record Raw(
            List<Object> entries, RestrictionFlags defaults, StageDisplay display, @Nullable JsonElement requires) {
    }

    private ChaptersKubeJSBridge() {
    }

    public static void defineStage(ResourceLocation id, Collection<?> entries) {
        defineStage(id, entries, RestrictionFlags.ALL);
    }

    public static void defineStage(ResourceLocation id, Collection<?> entries, RestrictionFlags defaults) {
        defineStage(id, entries, defaults, StageDisplay.DEFAULT, null);
    }

    /** @param requires a list of stage ids, or {@code null} */
    public static void defineStage(
            ResourceLocation id,
            Collection<?> entries,
            @Nullable RestrictionFlags defaults,
            StageDisplay display,
            @Nullable JsonElement requires) {
        Scripted scripted = SCRIPTED.get();
        RestrictionFlags flags = defaults == null ? RestrictionFlags.ALL : defaults;
        scripted.stages.put(id, new Raw(new ArrayList<>(entries), flags, display, requires));
        if (scripted.previousScriptBody != null) {
            scripted.fromScriptBody.add(id);
        } else {
            scripted.fromScriptBody.remove(id);
        }
        scripted.flushScheduled = true;
    }

    /** Whether a script defines this stage, also before the end of the tick, when the lock checks learn about it. */
    public static boolean defines(ResourceLocation id) {
        return SCRIPTED.get().stages.containsKey(id);
    }

    /** Called before the server scripts are loaded, at start and on every reload. */
    public static void onServerScriptsLoading() {
        Scripted scripted = SCRIPTED.get();
        scripted.previousScriptBody = Set.copyOf(scripted.fromScriptBody);
        scripted.fromScriptBody.clear();
    }

    /**
     * Drops the stages that the script bodies no longer define. Stages from an event such as
     * {@code ServerEvents.loaded} stay: KubeJS fires it once per server start, so nothing would define them again.
     *
     * @param scriptsFailed keeps the missing stages, so that a script error does not open their locks
     */
    public static void onServerScriptsLoaded(boolean scriptsFailed) {
        Scripted scripted = SCRIPTED.get();
        Set<ResourceLocation> previous = scripted.previousScriptBody;
        scripted.previousScriptBody = null;
        if (previous == null) {
            return;
        }
        for (ResourceLocation id : previous) {
            if (scripted.fromScriptBody.contains(id) || !scripted.stages.containsKey(id)) {
                continue;
            }
            if (scriptsFailed) {
                scripted.fromScriptBody.add(id);
                Chapters.LOGGER.warn("Keeping stage {}: a server script failed to load", id);
            } else {
                clearStage(id);
            }
        }
    }

    public static void clearStage(ResourceLocation id) {
        Scripted scripted = SCRIPTED.get();
        scripted.stages.remove(id);
        scripted.fromScriptBody.remove(id);
        scripted.flushScheduled = true;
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
        Scripted scripted = SCRIPTED.get();
        if (!scripted.flushScheduled) {
            return null;
        }
        scripted.flushScheduled = false;
        var defs = new ArrayList<StageDefinition>();
        var problems = new StageProblems();
        scripted.stages.forEach((id, raw) -> defs.add(buildDefinition(id, raw, problems.forStage(id))));
        return new StageManager.RuntimeStages(defs, problems);
    }

    private static StageDefinition buildDefinition(
            ResourceLocation id, Raw stage, Consumer<String> problems) {
        StageJsonCheck.checkStageIds("\"" + StageDefinition.REQUIRES + "\"", stage.requires(), problems);
        var definition = new StageDefinition.Builder(id).display(stage.display()).requires(stage.requires());
        for (Object lock : stage.entries()) {
            if (lock == null) {
                continue;
            }
            String raw;
            EntryOptions options = EntryOptions.of(stage.defaults());
            if (lock instanceof Map<?, ?> map) {
                JsonObject obj = GSON.toJsonTree(map).getAsJsonObject();
                JsonElement idEl = obj.has("id") ? obj.get("id") : obj.get("item");
                if (idEl == null || !idEl.isJsonPrimitive()) {
                    problems.accept("entry " + obj + " has no id");
                    continue;
                }
                raw = idEl.getAsString();
                StageJsonCheck.checkEntryFlags("'" + raw + "'", obj, problems);
                options = EntryOptions.fromJson(stage.defaults(), obj);
            } else {
                raw = lock.toString();
            }
            if (raw == null) {
                continue;
            }

            ContentKind kind = ContentKind.ofScriptEntry(raw);
            String entry = kind.withoutPrefix(raw);
            StageJsonCheck.checkEntry(kind == ContentKind.ITEM ? kind.listKey() : kind.noun(), entry, kind, problems);
            definition.add(kind, entry, options);
        }
        return definition.build();
    }
}
