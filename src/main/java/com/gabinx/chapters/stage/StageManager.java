package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageContentCheck;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.gabinx.chapters.logic.StageProblems;
import com.gabinx.chapters.logic.StageRuleCheck;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Reads the stages of one server and owns the live {@link StageBook}. NeoForge gets it as the reload listener of each
 * load, and {@link ServerState} holds it: see {@link #get}.
 */
public final class StageManager extends SimplePreparableReloadListener<StageManager.Files> {
    private static final FileToIdConverter LISTER = FileToIdConverter.json("chapters/stages");
    private static final Gson GSON = new GsonBuilder().create();
    /** Gives the stages that scripts changed since it was last asked, or {@code null}. */
    private static Supplier<RuntimeStages> scriptedStages = () -> null;

    private final StageBook book = new StageBook(RegistryContentCatalog.INSTANCE);
    /** Read from the datapacks, waiting for the game to bind the tags of the same load. */
    @Nullable
    private Loaded pending;
    /** In the book, waiting for a running server to be checked against its recipes and dimensions. */
    @Nullable
    private Loaded unchecked;
    /** Of the load that is in the book. */
    private List<SkippedFile> skippedFiles = List.of();
    private int datapackProblems;
    private int scriptProblems;
    private int ruleProblems;
    /** Whether the rules between stages wait for the first tick: scripts can define stages until then. */
    private boolean rulesUnchecked;

    /** Stages from scripts, with the mistakes found while reading them. */
    public record RuntimeStages(Collection<StageDefinition> definitions, StageProblems problems) {
    }

    /** Files that are valid JSON, and for each of the others the reason why it is not. */
    protected record Files(Map<ResourceLocation, JsonElement> read, Map<ResourceLocation, String> unreadable) {
    }

    /** A stage file that could not be read. {@code keptStage}: the stage still has the definition it had before. */
    public record SkippedFile(String file, boolean keptStage) {
    }

    private record Loaded(
            Map<ResourceLocation, StageDefinition> definitions, StageProblems problems, List<SkippedFile> skipped) {
    }

    StageManager() {
    }

    /** The one of the current server. Runs on every lock check. */
    public static StageManager get() {
        return ServerState.current().stages();
    }

    /** Called once while the mod is constructed, by the bridge of a mod whose scripts define stages. */
    public static void useScriptedStages(Supplier<RuntimeStages> source) {
        scriptedStages = source;
    }

    public StageBook book() {
        return book;
    }

    /** The broken files of the last load. */
    public List<SkippedFile> skippedFiles() {
        return skippedFiles;
    }

    /** The broken files whose stage is missing, so that what they lock is open. */
    public List<String> filesWithoutStage() {
        return skippedFiles.stream().filter(skipped -> !skipped.keptStage()).map(SkippedFile::file).toList();
    }

    /** Mistakes in the files and scripts that did load. The log lists them. */
    public int problemCount() {
        return datapackProblems + scriptProblems + ruleProblems;
    }

    @Override
    protected Files prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        Files files = new Files(new LinkedHashMap<>(), new LinkedHashMap<>());
        LISTER.listMatchingResources(resourceManager).forEach((file, resource) -> {
            ResourceLocation id = LISTER.fileToId(file);
            try (Reader reader = resource.openAsReader()) {
                files.read().put(id, GsonHelper.fromJson(GSON, reader, JsonElement.class));
            } catch (IOException | RuntimeException e) {
                files.unreadable().put(id, String.valueOf(e.getMessage()));
            }
        });
        return files;
    }

    @Override
    protected void apply(Files files, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, StageDefinition> next = new LinkedHashMap<>();
        StageProblems problems = new StageProblems();
        List<SkippedFile> skipped = new ArrayList<>();
        files.unreadable().forEach((id, reason) -> skipped.add(skipFile(id, reason, next)));
        files.read().forEach((id, json) -> {
            // One bad file must not take the other stages, or the whole server reload, down with it.
            try {
                StageJsonCheck.check(json, problems.forStage(id));
                next.put(id, StageDefinition.fromJson(id, json.getAsJsonObject()));
            } catch (JsonParseException e) {
                skipped.add(skipFile(id, e.getMessage(), next));
            } catch (RuntimeException e) {
                Chapters.LOGGER.error("Unexpected error in stage file {}", fileOf(id), e);
                skipped.add(skipFile(id, e.toString(), next));
            }
        });
        pending = new Loaded(next, problems, List.copyOf(skipped));
        Chapters.LOGGER.info("Loaded {} datapack stage definitions", next.size());
    }

    /**
     * On a running server the stage keeps the definition it had, so that a typo followed by {@code /reload} does not
     * open its locks. At the first load there is no server yet, and the book is empty.
     */
    private SkippedFile skipFile(ResourceLocation id, String reason, Map<ResourceLocation, StageDefinition> next) {
        Optional<StageDefinition> previous =
                ServerLifecycleHooks.getCurrentServer() == null ? Optional.empty() : book.getDatapack(id);
        if (previous.isPresent()) {
            next.put(id, previous.get());
            Chapters.LOGGER.error("Skipped stage file {}: {}. The stage keeps its previous definition", fileOf(id), reason);
        } else {
            Chapters.LOGGER.error("Skipped stage file {}: {}", fileOf(id), reason);
        }
        return new SkippedFile(fileOf(id), previous.isPresent());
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
        skippedFiles = loaded.skipped();
        // Null on the first start: the server does not exist yet, and onServerStarted does the rest.
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            book.replaceDatapack(loaded.definitions());
            return;
        }
        // The scripts of this reload have already run. Taking their stages now spares a second rebuild and broadcast.
        RuntimeStages scripted = scriptedStages.get();
        if (scripted == null) {
            book.replaceDatapack(loaded.definitions());
        } else {
            book.replaceAll(loaded.definitions(), scripted.definitions());
        }
        auditLoadedPlayersAfterReload();
        StageChanges.effects().broadcastLocks();
        reportDatapackProblems();
        if (scripted != null) {
            scriptProblems = report(scripted.definitions(), scripted.problems());
        }
        checkRules();
    }

    /** @param problems what the caller has already found while reading the entries */
    public void setRuntimeDefinitions(Collection<StageDefinition> runtime, StageProblems problems) {
        book.setRuntimeDefinitions(runtime);
        auditLoadedPlayersAfterReload();
        StageChanges.effects().broadcastLocks();
        if (ServerLifecycleHooks.getCurrentServer() != null) {
            scriptProblems = report(runtime, problems);
            checkRules();
        }
    }

    /**
     * Takes stage files that a command has just written, without a {@code /reload}: the recipes, tags and other stages of
     * the server are the same as before. The files are in a datapack, so the next reload reads the same.
     *
     * @return the mistakes in them, which are also in the log
     * @throws JsonParseException when one of them cannot be read as a stage; nothing has changed then
     */
    public StageProblems updateFiles(Map<ResourceLocation, JsonObject> files) {
        StageProblems problems = new StageProblems();
        Map<ResourceLocation, StageDefinition> changed = new LinkedHashMap<>();
        files.forEach((id, json) -> {
            StageJsonCheck.check(json, problems.forStage(id));
            changed.put(id, StageDefinition.fromJson(id, json));
        });
        book.updateDatapack(changed);
        skippedFiles = skippedFiles.stream()
                .filter(skipped -> files.keySet().stream().noneMatch(id -> fileOf(id).equals(skipped.file())))
                .toList();
        auditLoadedPlayersAfterReload();
        StageChanges.effects().broadcastLocks();
        // The number is about every file, the log about the new ones.
        StageProblems all = new StageProblems();
        StageContentCheck.check(book.allDefinitions().values().stream()
                .filter(stage -> book.getDatapack(stage.id()).orElse(null) == stage).toList(), book.catalog(), all);
        datapackProblems = all.count() + problems.count();
        report(changed.values(), problems);
        checkRules();
        return problems;
    }

    private void reportDatapackProblems() {
        Loaded loaded = unchecked;
        unchecked = null;
        if (loaded != null) {
            datapackProblems = report(loaded.definitions().values(), loaded.problems());
        }
    }

    /**
     * Only while a server runs: the check asks it for its recipes and dimensions.
     *
     * @return the number of problems
     */
    private int report(Collection<StageDefinition> definitions, StageProblems problems) {
        StageContentCheck.check(definitions, book.catalog(), problems);
        return log(problems);
    }

    /** Once the stages of files and scripts are all there: they can name each other. */
    private void checkRules() {
        rulesUnchecked = false;
        StageProblems problems = new StageProblems();
        StageRuleCheck.check(book.allDefinitions(), problems);
        StageRuleCheck.checkReplaced(book, problems);
        ruleProblems = log(problems);
    }

    /** One field to look at. {@code ServerEvents.loaded} of KubeJS has run before the first tick ends. */
    public void onServerTick(ServerTickEvent.Post event) {
        if (rulesUnchecked) {
            checkRules();
        }
    }

    private static int log(StageProblems problems) {
        if (!problems.isEmpty()) {
            Chapters.LOGGER.warn(String.join("\n", problems.lines()));
        }
        return problems.count();
    }

    /**
     * The first datapack load runs before the server exists, so dimension tags, recipe types and item components
     * resolve to nothing then. Rebuild once the server runs so those entries lock from the first login, not only after
     * /reload.
     */
    public void onServerStarted(ServerStartedEvent event) {
        if (book.needsRunningServer()) {
            book.rebuild();
            Chapters.LOGGER.info("Rebuilt stage indices now that the server runs");
        }
        reportDatapackProblems();
        rulesUnchecked = true;
    }

    private static void auditLoadedPlayersAfterReload() {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            StageChanges.effects().enforceLocks(player);
        }
    }

    public Map<ResourceLocation, Set<ResourceLocation>> itemStagesIndexView() {
        return book.index().stages(ContentKind.ITEM);
    }

    public Map<ResourceLocation, Set<ResourceLocation>> fluidStagesIndexView() {
        return book.index().stages(ContentKind.FLUID);
    }

    public Map<ResourceLocation, Set<ResourceLocation>> chemicalStagesIndexView() {
        return book.index().stages(ContentKind.CHEMICAL);
    }

    public Map<ResourceLocation, Set<ResourceLocation>> recipeStagesIndexView() {
        return book.index().stages(ContentKind.RECIPE);
    }

    public Map<ResourceLocation, Set<ResourceLocation>> dimensionStagesIndexView() {
        return book.index().stages(ContentKind.DIMENSION);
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
