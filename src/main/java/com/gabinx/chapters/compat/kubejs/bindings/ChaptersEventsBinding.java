package com.gabinx.chapters.compat.kubejs.bindings;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.compat.kubejs.ChaptersKubeEvents;
import com.gabinx.chapters.compat.kubejs.ChaptersKubeJSBridge;
import com.gabinx.chapters.logic.RestrictionFlags;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageDisplay;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.latvian.mods.kubejs.event.EventHandler;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.function.Consumer;

public final class ChaptersEventsBinding {
    private static final Gson GSON = new Gson();

    /** {@code ChaptersEvents.stageAdded(event => ...)}, or with a stage id first to hear about that stage only. */
    public final EventHandler stageAdded = ChaptersKubeEvents.STAGE_ADDED;
    /** Same as {@link #stageAdded}, when a player loses a stage. */
    public final EventHandler stageRemoved = ChaptersKubeEvents.STAGE_REMOVED;

    /**
     * Entries match datapack-style item lines ({@code minecraft:apple}, {@code #tag}, {@code @mod_id}).
     * A leading {@code @} also applies to every fluid and every Mekanism chemical registered under that namespace (same as datapack {@code namespaces}).
     * Optional {@code fluid:} prefix for fluids only ({@code fluid:minecraft:lava}, {@code fluid:#c:water}, {@code fluid:@mod_id}).
     * Optional {@code chemical:} prefix for Mekanism chemicals only ({@code chemical:mekanism:hydrogen}, {@code chemical:#mekanism:dirty}, {@code chemical:@mekanism}) when Mekanism is installed.
     * Optional {@code recipe:} prefix locks a recipe by id only ({@code recipe:minecraft:diamond_pickaxe}); the output item can stay visible if not otherwise locked.
     * Optional {@code dimension:} prefix locks a dimension by id ({@code dimension:minecraft:the_nether}, {@code dimension:#ns:tag}, {@code dimension:@modid}).
     * Optional {@code entity:} prefix locks an entity type ({@code entity:minecraft:villager}, {@code entity:#minecraft:raiders}, {@code entity:@modid}).
     * <p>
     * {@code recipe:@mod_id} takes the recipes of a mod and {@code recipe_type:minecraft:smelting} those of a type.
     * A {@code !} takes content out of the tags and mods of the list: {@code !create:wrench}, {@code fluid:!#c:water}.
     * <p>
     * Object entries are also accepted: {@code { id: 'minecraft:diamond', hideInViewers: false }}, with
     * {@code withStages: ['mypack:tier0']} when the stage unlocks it only next to others, and with {@code components} or
     * {@code predicates} for some stacks of an item.
     * <p>
     * Optional third argument: stage-wide restriction defaults, e.g.
     * {@code defineStage('mypack:tier1', ['minecraft:diamond'], { hideInViewers: false })}. Like a stage file, it also
     * takes the {@code name} that players read, {@code hidden}, and the stages that this one {@code requires}.
     */
    public void defineStage(String id, Collection<?> locks) {
        defineStage(id, locks, null);
    }

    public void defineStage(String id, Collection<?> locks, Object restrictions) {
        ResourceLocation stageId = ResourceLocation.tryParse(id);
        if (stageId == null || locks == null) {
            Chapters.LOGGER.warn("defineStage ignored: '{}' {}", id, stageId == null ? "is not a valid id" : "has no list");
            return;
        }

        var entries = new ArrayList<>(locks.size());
        for (Object lock : locks) {
            if (lock != null) {
                entries.add(lock);
            }
        }

        RestrictionFlags defaults = RestrictionFlags.ALL;
        StageDisplay display = StageDisplay.DEFAULT;
        JsonElement requires = null;
        if (restrictions != null) {
            JsonElement el = GSON.toJsonTree(restrictions);
            if (el.isJsonObject()) {
                JsonObject flags = el.getAsJsonObject();
                Consumer<String> problems = problem -> Chapters.LOGGER.warn("Stage {}: {}", stageId, problem);
                StageDisplay.check(flags, problems);
                display = StageDisplay.takeFrom(flags);
                requires = flags.remove(StageDefinition.REQUIRES);
                StageJsonCheck.checkFlags("restrictions", flags, problems);
                defaults = RestrictionFlags.fromJson(flags);
            } else {
                Chapters.LOGGER.warn("Stage {}: the restrictions must be an object, found {}", stageId, el);
            }
        }

        ChaptersKubeJSBridge.defineStage(stageId, entries, defaults, display, requires);
    }

    public void clearStage(String id) {
        ResourceLocation stageId = ResourceLocation.tryParse(id);
        if (stageId != null) {
            ChaptersKubeJSBridge.clearStage(stageId);
        }
    }
}
