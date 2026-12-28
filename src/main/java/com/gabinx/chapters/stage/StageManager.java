package com.gabinx.chapters.stage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.event.DimensionHandler;
import com.gabinx.chapters.event.InventoryAuditor;
import com.gabinx.chapters.logic.RegistryContentCatalog;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageContentCheck;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.gabinx.chapters.logic.StageProblems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * NeoForge reload listener that owns the live {@link StageBook} singleton used by the game.
 */
public final class StageManager extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().create();
    private static final StageManager INSTANCE = new StageManager();

    private final StageBook book = new StageBook(RegistryContentCatalog.INSTANCE);
    /** Read from the datapacks, waiting for the game to bind the tags of the same load. */
    @Nullable
    private Loaded pending;
    /** In the book, waiting for a running server to be checked against its recipes and dimensions. */
    @Nullable
    private Loaded unchecked;

    private record Loaded(Map<ResourceLocation, StageDefinition> definitions, StageProblems problems) {
    }

    private StageManager() {
        super(GSON, "chapters/stages");
    }

    public static StageManager get() {
        return INSTANCE;
    }

    public StageBook book() {
        return book;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, StageDefinition> next = new LinkedHashMap<>();
        StageProblems problems = new StageProblems();
        objects.forEach((id, json) -> {
            // One bad file must not take the other stages, or the whole server reload, down with it.
            try {
                StageJsonCheck.check(json, problems.forStage(id));
                next.put(id, StageDefinition.fromJson(id, json.getAsJsonObject()));
            } catch (JsonParseException e) {
                Chapters.LOGGER.error("Skipped stage file {}: {}", fileOf(id), e.getMessage());
            } catch (RuntimeException e) {
                Chapters.LOGGER.error("Skipped stage file {}", fileOf(id), e);
            }
        });
        pending = new Loaded(next, problems);
        Chapters.LOGGER.info("Loaded {} datapack stage definitions", next.size());
    }

    private static String fileOf(ResourceLocation stageId) {
        return "data/" + stageId.getNamespace() + "/chapters/stages/" + stageId.getPath() + ".json";
    }

    /**
     * The game binds tags after every reload listener has finished, so {@code #tag} entries can only be resolved
     * here. The indices are built once per load, from the stages {@link #apply} has just read.
     */
    public void onTagsUpdated(TagsUpdatedEvent event) {
        Loaded loaded = pending;
        if (loaded == null || event.getUpdateCause() != TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
            return;
        }
        pending = null;
        unchecked = loaded;
        book.replaceDatapack(loaded.definitions());
        // Null on the first start: the server does not exist yet, and onServerStarted does the rest.
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            auditLoadedPlayersAfterReload();
            ChaptersAPI.broadcastStageIndices();
            reportDatapackProblems(server);
        }
    }

    /** @param problems what the caller has already found while reading the entries */
    public void setRuntimeDefinitions(Collection<StageDefinition> runtime, StageProblems problems) {
        book.setRuntimeDefinitions(runtime);
        auditLoadedPlayersAfterReload();
        ChaptersAPI.broadcastStageIndices();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            report(runtime, problems, server);
        }
    }

    private void reportDatapackProblems(MinecraftServer server) {
        Loaded loaded = unchecked;
        unchecked = null;
        if (loaded != null) {
            report(loaded.definitions().values(), loaded.problems(), server);
        }
    }

    private void report(Collection<StageDefinition> definitions, StageProblems problems, MinecraftServer server) {
        StageContentCheck.check(definitions, book.catalog(), new StageContentCheck.KnownIds(
                BuiltInRegistries.ITEM::containsKey,
                BuiltInRegistries.FLUID::containsKey,
                id -> server.getRecipeManager().byKey(id).isPresent(),
                id -> server.getLevel(ResourceKey.create(Registries.DIMENSION, id)) != null), problems);
        if (!problems.isEmpty()) {
            Chapters.LOGGER.warn(String.join("\n", problems.lines()));
        }
    }

    /**
     * The first datapack load runs before the server exists, so dimension tags and namespaces resolve to nothing
     * then. Rebuild once the levels are loaded so those entries lock from the first login, not only after /reload.
     */
    public void onServerStarted(ServerStartedEvent event) {
        if (book.usesDimensionExpansion()) {
            book.rebuild();
            Chapters.LOGGER.info("Rebuilt stage indices now that dimensions are loaded");
        }
        reportDatapackProblems(event.getServer());
    }

    private static void auditLoadedPlayersAfterReload() {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            InventoryAuditor.auditNow(player);
            DimensionHandler.auditNow(player);
        }
    }

    public Map<ResourceLocation, Set<ResourceLocation>> itemStagesIndexView() {
        return book.itemStagesIndexView();
    }

    public Map<ResourceLocation, Set<ResourceLocation>> fluidStagesIndexView() {
        return book.fluidStagesIndexView();
    }

    public Map<ResourceLocation, Set<ResourceLocation>> chemicalStagesIndexView() {
        return book.chemicalStagesIndexView();
    }

    public Map<ResourceLocation, Set<ResourceLocation>> recipeStagesIndexView() {
        return book.recipeStagesIndexView();
    }

    public Map<ResourceLocation, Set<ResourceLocation>> dimensionStagesIndexView() {
        return book.dimensionStagesIndexView();
    }

    public Map<ResourceLocation, StageDefinition> allDefinitions() {
        return book.allDefinitions();
    }

    public Optional<StageDefinition> get(ResourceLocation stageId) {
        return book.get(stageId);
    }

    public Set<ResourceLocation> stageIds() {
        return book.stageIds();
    }
}
