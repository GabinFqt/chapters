package com.gabinx.chapters.compat.kubejs;

import com.gabinx.chapters.logic.ScriptStage;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.gabinx.chapters.logic.StageProblems;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The stages that the scripts of one server define. What becomes of those that a broken script no longer defines is up to
 * the core, which knows what the world had: see {@link StageManager.ScriptLoad}.
 */
public final class ChaptersKubeJSBridge {
    private static final ServerState.Part<Scripted> SCRIPTED = ServerState.part(Scripted::new);

    private static final class Scripted {
        /** In the order in which they were first defined. {@link #inOrder} says what counts. */
        final Map<ResourceLocation, Raw> stages = Collections.synchronizedMap(new LinkedHashMap<>());
        /** Stages defined while the server scripts themselves were running, so the next load defines them again. */
        final Set<ResourceLocation> fromScriptBody = Collections.synchronizedSet(new LinkedHashSet<>());
        volatile boolean loading;
        volatile boolean flushScheduled;
        /** Of the last load. */
        volatile List<String> loadErrors = List.of();
        /** Of {@code ServerEvents.loaded}. KubeJS fires it once per server, so nothing mends them before the next start. */
        volatile List<String> startErrors = List.of();
    }

    /** One stage as the script wrote it. It is only read in {@link #takeScheduled}. */
    private record Raw(List<Object> entries, @Nullable JsonObject options) {
    }

    private ChaptersKubeJSBridge() {
    }

    public static void defineStage(ResourceLocation id, Collection<?> entries) {
        defineStage(id, entries, null);
    }

    /** @param options what a script gives after the entries, or {@code null}: see {@link ScriptStage} */
    public static void defineStage(ResourceLocation id, Collection<?> entries, @Nullable JsonObject options) {
        Scripted scripted = SCRIPTED.get();
        scripted.stages.put(id, new Raw(new ArrayList<>(entries), options));
        if (scripted.loading) {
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

    /**
     * Called before the server scripts are loaded, at start and on every reload. Drops the stages of the script bodies,
     * which now define them again. Stages from an event such as {@code ServerEvents.loaded} stay: KubeJS fires it once per
     * server start, so nothing would.
     */
    public static void onServerScriptsLoading() {
        Scripted scripted = SCRIPTED.get();
        scripted.stages.keySet().removeAll(List.copyOf(scripted.fromScriptBody));
        scripted.fromScriptBody.clear();
        scripted.loading = true;
    }

    /** @param errors why scripts failed to load, empty when all is well */
    public static void onServerScriptsLoaded(List<String> errors) {
        Scripted scripted = SCRIPTED.get();
        scripted.loading = false;
        scripted.loadErrors = List.copyOf(errors);
        scripted.flushScheduled = true;
    }

    /** @param errors what went wrong in {@code ServerEvents.loaded}, which can define stages too */
    public static void onStartEventFailed(List<String> errors) {
        Scripted scripted = SCRIPTED.get();
        scripted.startErrors = List.copyOf(errors);
        scripted.flushScheduled = true;
    }

    public static void clearStage(ResourceLocation id) {
        Scripted scripted = SCRIPTED.get();
        scripted.stages.remove(id);
        scripted.fromScriptBody.remove(id);
        scripted.flushScheduled = true;
        StageManager.get().forgetScriptStage(id);
    }

    /**
     * The stages of the scripts when they changed since the last call, else {@code null}. {@link StageManager} asks once a
     * tick, and on {@code /reload}, which takes them together with the datapack stages.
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
        Map<ResourceLocation, Throwable> unreadable = new LinkedHashMap<>();
        Map<ResourceLocation, JsonObject> files = new LinkedHashMap<>();
        inOrder(scripted).forEach((id, raw) -> {
            // A script can put any object in there: one that throws when it is read, or that contains itself.
            try {
                JsonObject file = ScriptStage.toFile(raw.entries(), raw.options(), problems.forStage(id));
                StageJsonCheck.check(file, problems.forStage(id));
                defs.add(StageDefinition.fromJson(id, file));
                files.put(id, file);
            } catch (RuntimeException | StackOverflowError e) {
                unreadable.put(id, e);
            }
        });
        List<String> errors = new ArrayList<>(scripted.loadErrors);
        errors.addAll(scripted.startErrors);
        return new StageManager.RuntimeStages(defs, problems, unreadable, new StageManager.ScriptLoad(files, errors));
    }

    /**
     * As the scripts define them: first those of the script bodies, then those of events. The same after a start and after
     * a reload, where the events do not run again. Where two stages say something else about one content, the first counts.
     */
    private static Map<ResourceLocation, Raw> inOrder(Scripted scripted) {
        Map<ResourceLocation, Raw> ordered = new LinkedHashMap<>();
        for (ResourceLocation id : List.copyOf(scripted.fromScriptBody)) {
            Raw raw = scripted.stages.get(id);
            if (raw != null) {
                ordered.put(id, raw);
            }
        }
        Map<ResourceLocation, Raw> all;
        synchronized (scripted.stages) {
            all = new LinkedHashMap<>(scripted.stages);
        }
        all.forEach(ordered::putIfAbsent);
        return ordered;
    }
}
