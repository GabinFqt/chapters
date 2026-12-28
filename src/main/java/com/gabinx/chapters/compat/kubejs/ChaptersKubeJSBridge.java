package com.gabinx.chapters.compat.kubejs;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.logic.RestrictionFlags;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.gabinx.chapters.logic.StageJsonCheck.EntryKind;
import com.gabinx.chapters.logic.StageProblems;
import com.gabinx.chapters.stage.StageDefinition;
import com.gabinx.chapters.stage.StageManager;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class ChaptersKubeJSBridge {
    private static final Gson GSON = new Gson();
    private static final Map<ResourceLocation, List<Object>> RAW = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, RestrictionFlags> STAGE_DEFAULTS = new ConcurrentHashMap<>();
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
        RAW.put(id, new ArrayList<>(entries));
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
    public static void onServerStopped(ServerStoppedEvent event) {
        if (RAW.isEmpty()) {
            return;
        }
        RAW.clear();
        STAGE_DEFAULTS.clear();
        FROM_SCRIPT_BODY.clear();
        flushScheduled = true;
    }

    public static void clearStage(ResourceLocation id) {
        RAW.remove(id);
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
        var items = new LinkedHashMap<ResourceLocation, RestrictionFlags>();
        var tags = new LinkedHashMap<TagKey<Item>, RestrictionFlags>();
        var namespaces = new LinkedHashMap<String, RestrictionFlags>();
        var fluids = new LinkedHashMap<ResourceLocation, RestrictionFlags>();
        var fluidTags = new LinkedHashMap<TagKey<Fluid>, RestrictionFlags>();
        var fluidNamespaces = new LinkedHashMap<String, RestrictionFlags>();
        var chemicals = new LinkedHashMap<ResourceLocation, RestrictionFlags>();
        var chemicalTags = new LinkedHashMap<ResourceLocation, RestrictionFlags>();
        var chemicalNamespaces = new LinkedHashMap<String, RestrictionFlags>();
        var recipes = new LinkedHashMap<ResourceLocation, RestrictionFlags>();
        var dimensions = new LinkedHashMap<ResourceLocation, RestrictionFlags>();
        var dimensionTags = new LinkedHashMap<ResourceLocation, RestrictionFlags>();
        var dimensionNamespaces = new LinkedHashMap<String, RestrictionFlags>();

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

            checkEntry(raw, problems);
            if (raw.regionMatches(true, 0, "fluid:", 0, 6)) {
                StageDefinition.accumulateFluidEntry(
                        raw.substring(6).trim(), flags, fluids, fluidTags, fluidNamespaces);
            } else if (raw.regionMatches(true, 0, "chemical:", 0, 9)) {
                StageDefinition.accumulateChemicalEntry(
                        raw.substring(9).trim(), flags, chemicals, chemicalTags, chemicalNamespaces);
            } else if (raw.regionMatches(true, 0, "recipe:", 0, 7)) {
                StageDefinition.accumulateRecipeEntry(raw.substring(7).trim(), flags, recipes);
            } else if (raw.regionMatches(true, 0, "dimension:", 0, 10)) {
                StageDefinition.accumulateDimensionEntry(
                        raw.substring(10).trim(), flags, dimensions, dimensionTags, dimensionNamespaces);
            } else {
                StageDefinition.accumulateEntry(raw, flags, items, tags, namespaces);
                if (raw.trim().startsWith("@")) {
                    StageDefinition.accumulateFluidEntry(raw.trim(), flags, fluids, fluidTags, fluidNamespaces);
                    StageDefinition.accumulateChemicalEntry(
                            raw.trim(), flags, chemicals, chemicalTags, chemicalNamespaces);
                }
            }
        }

        return new StageDefinition(
                id,
                items,
                tags,
                namespaces,
                fluids,
                fluidTags,
                fluidNamespaces,
                chemicals,
                chemicalTags,
                chemicalNamespaces,
                recipes,
                dimensions,
                dimensionTags,
                dimensionNamespaces);
    }

    private static void checkEntry(String raw, Consumer<String> problems) {
        for (String prefix : new String[] {"fluid:", "chemical:", "dimension:", "recipe:"}) {
            if (raw.regionMatches(true, 0, prefix, 0, prefix.length())) {
                EntryKind kind = prefix.equals("recipe:") ? EntryKind.ID : EntryKind.CONTENT;
                StageJsonCheck.checkEntry(prefix.substring(0, prefix.length() - 1), raw.substring(prefix.length()), kind, problems);
                return;
            }
        }
        StageJsonCheck.checkEntry("items", raw, EntryKind.CONTENT, problems);
    }
}
