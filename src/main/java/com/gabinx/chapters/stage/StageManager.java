package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.logic.LockTotals;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageContentCheck;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.gabinx.chapters.logic.StageProblems;
import com.gabinx.chapters.logic.StageRuleCheck;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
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

//? if <26 {
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.util.GsonHelper;
//?} else {
/*import com.google.gson.JsonParser;
*///?}

/**
 * Reads the stages of one server and owns the live {@link StageBook}. NeoForge gets it as the reload listener of each
 * load, and {@link ServerState} holds it: see {@link #get}.
 */
public final class StageManager extends SimplePreparableReloadListener<StageManager.Files> {
    private static final FileToIdConverter LISTER = FileToIdConverter.json("chapters/stages");
    //? if <26 {
    private static final Gson GSON = new GsonBuilder().create();
    //?}

    private final StageBook book = new StageBook(RegistryContentCatalog.INSTANCE);
    private final RuntimeSources runtimeSources = new RuntimeSources(StageManager::knownStages);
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

    /**
     * Stages from scripts and other mods, with the mistakes found while reading them.
     *
     * @param unreadable stages that are defined and could not be read at all, with the reason
     * @param scripts    how the scripts loaded, {@code null} when the stages come from another mod
     */
    public record RuntimeStages(
            Collection<StageDefinition> definitions, StageProblems problems, Map<ResourceLocation, Throwable> unreadable,
            @Nullable ScriptLoad scripts) {
        RuntimeStages(Collection<StageDefinition> definitions, StageProblems problems) {
            this(definitions, problems, Map.of(), null);
        }
    }

    /**
     * @param files  each stage that was read, as what its file would hold: the world remembers it for the next start
     * @param errors why scripts failed to load. The stages that are missing then have their last definition
     */
    public record ScriptLoad(Map<ResourceLocation, JsonObject> files, List<String> errors) {
    }

    /** Files that are valid JSON, and for each of the others the reason why it is not. */
    protected record Files(Map<ResourceLocation, JsonElement> read, Map<ResourceLocation, String> unreadable) {
    }

    /** A stage file that could not be read. {@code keptStage}: the stage has the last definition that the world knows. */
    public record SkippedFile(String file, boolean keptStage) {
    }

    /**
     * @param files  what the definitions were read from
     * @param broken the other stage files, with the reason
     */
    private record Loaded(
            Map<ResourceLocation, StageDefinition> definitions, StageProblems problems,
            Map<ResourceLocation, JsonObject> files, Map<ResourceLocation, String> broken) {
    }

    StageManager() {
    }

    /** The one of the current server. Runs on every lock check. */
    public static StageManager get() {
        return ServerState.current().stages();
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

    /** Stages of scripts and other mods that could not be read. Those that were read before are still there. */
    public List<String> unreadableStages() {
        return runtimeSources.unreadable();
    }

    /** Those of {@link #unreadableStages} without an earlier definition, so that what they lock is open. */
    public List<String> unreadableAndOpenStages() {
        return runtimeSources.unreadableAndOpen();
    }

    /** Why the scripts of the last load failed, one line each. Empty when they all worked. */
    public List<String> scriptErrors() {
        RuntimeSources.BrokenScripts broken = runtimeSources.brokenScripts();
        return broken == null ? List.of() : broken.errors();
    }

    /** The stages that no script defines while one fails, and that have their last definition. */
    public List<ResourceLocation> keptScriptStages() {
        RuntimeSources.BrokenScripts broken = runtimeSources.brokenScripts();
        return broken == null ? List.of() : broken.kept();
    }

    /** Whether scripts fail in a world that has never seen them work, so that nobody knows which stages are missing. */
    public boolean mayMissScriptStages() {
        RuntimeSources.BrokenScripts broken = runtimeSources.brokenScripts();
        return broken != null && broken.open();
    }

    /** A script has taken this stage away itself: it does not come back while a script fails. */
    public void forgetScriptStage(ResourceLocation id) {
        KnownStages world = knownStages();
        if (world != null) {
            world.forgetScript(id);
        }
    }

    @Nullable
    private static KnownStages knownStages() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        // The levels are made after the first load of the scripts.
        return server == null || server.overworld() == null ? null : KnownStages.get(server);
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
                //? if <26 {
                files.read().put(id, GsonHelper.fromJson(GSON, reader, JsonElement.class));
                //?} else {
                /*files.read().put(id, JsonParser.parseReader(reader));
                *///?}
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
        Map<ResourceLocation, JsonObject> read = new LinkedHashMap<>();
        Map<ResourceLocation, String> broken = new LinkedHashMap<>(files.unreadable());
        files.read().forEach((id, json) -> {
            // One bad file must not take the other stages, or the whole server reload, down with it.
            try {
                StageJsonCheck.check(json, problems.forStage(id));
                next.put(id, StageDefinition.fromJson(id, json.getAsJsonObject()));
                read.put(id, json.getAsJsonObject());
            } catch (JsonParseException e) {
                broken.put(id, e.getMessage());
            } catch (RuntimeException e) {
                Chapters.LOGGER.error("Unexpected error in stage file {}", fileOf(id), e);
                broken.put(id, e.toString());
            }
        });
        pending = new Loaded(next, problems, read, broken);
    }

    /**
     * The stages of the broken files, with the definitions that they last had in this world, so that a typo does not open
     * their locks: neither after a {@code /reload}, nor after a restart. The files that were read are kept for next time.
     */
    private Map<ResourceLocation, StageDefinition> lastKnown(Loaded loaded, MinecraftServer server) {
        KnownStages world = KnownStages.get(server);
        Map<ResourceLocation, StageDefinition> found = new LinkedHashMap<>();
        List<SkippedFile> skipped = new ArrayList<>();
        loaded.broken().forEach((id, reason) -> {
            Optional<StageDefinition> last = book.getDatapack(id).or(() -> world.definition(id));
            last.ifPresent(definition -> found.put(id, definition));
            skipped.add(new SkippedFile(fileOf(id), last.isPresent()));
            Chapters.LOGGER.error("Skipped stage file {}: {}. {}", fileOf(id), reason, last.isPresent()
                    ? "The stage keeps its previous definition"
                    : "This world knows no earlier version of it, so WHAT IT LOCKS IS OPEN");
        });
        skippedFiles = List.copyOf(skipped);
        world.replace(loaded.files(), loaded.broken().keySet());
        return found;
    }

    private static String fileOf(ResourceLocation stageId) {
        return "data/" + stageId.getNamespace() + "/chapters/stages/" + stageId.getPath() + ".json";
    }

    /**
     * The game binds tags after every reload listener has finished, so {@code #tag} entries can only be resolved
     * here. The indices are built once per load, from the stages {@link #apply} has just read.
     */
    //? if <26 {
    public void onTagsUpdated(TagsUpdatedEvent event) {
        Loaded loaded = pending;
        if (loaded == null || event.getUpdateCause() != TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
    //?} else {
    /*public void onTagsUpdated(TagsUpdatedEvent.ServerDataLoad event) {
        Loaded loaded = pending;
        if (loaded == null) {
    *///?}
            return;
        }
        pending = null;
        unchecked = loaded;
        // Null on the first start: the server does not exist yet, and onServerStarted does the rest.
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            // strictLoading can stop the server before that, so the reasons are in the log already.
            loaded.broken().forEach((id, reason) -> Chapters.LOGGER.error("Skipped stage file {}: {}", fileOf(id), reason));
            skippedFiles = loaded.broken().keySet().stream().map(id -> new SkippedFile(fileOf(id), false)).toList();
            book.replaceDatapack(loaded.definitions());
            return;
        }
        loaded.definitions().putAll(lastKnown(loaded, server));
        // The scripts of this reload have already run. Taking their stages now spares a second rebuild and broadcast.
        RuntimeStages scripted = runtimeSources.takeChanges();
        if (scripted == null) {
            book.replaceDatapack(loaded.definitions());
        } else {
            book.replaceAll(loaded.definitions(), scripted.definitions());
        }
        auditLoadedPlayersAfterReload();
        Extensions.effects().broadcastLocks();
        reportDatapackProblems();
        if (scripted != null) {
            scriptProblems = report(scripted.definitions(), scripted.problems());
        }
        checkRules();
    }

    /** @param problems what was already found while reading the entries */
    private void setRuntimeDefinitions(Collection<StageDefinition> runtime, StageProblems problems) {
        book.setRuntimeDefinitions(runtime);
        auditLoadedPlayersAfterReload();
        Extensions.effects().broadcastLocks();
        if (ServerLifecycleHooks.getCurrentServer() != null) {
            scriptProblems = report(runtime, problems);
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
        KnownStages.get(ServerLifecycleHooks.getCurrentServer()).update(files);
        skippedFiles = skippedFiles.stream()
                .filter(skipped -> files.keySet().stream().noneMatch(id -> fileOf(id).equals(skipped.file())))
                .toList();
        auditLoadedPlayersAfterReload();
        Extensions.effects().broadcastLocks();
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
            Chapters.LOGGER.info("Loaded {} datapack stage definitions and {} from scripts and mods. {}",
                    loaded.definitions().size(), book.runtimeCount(), LockTotals.of(book.index()));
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
        StageRuleCheck.checkGrants(book, problems);
        StageRuleCheck.checkFlags(book, problems);
        ruleProblems = log(problems);
    }

    /**
     * Takes the stages of scripts and other mods together, once a tick, so that a script can define many without a new
     * index for each. One field to look at for each source. The first time it is in {@link #onServerStarted}, and the
     * rules are checked after the first tick, for what mods define while the server starts.
     */
    public void onServerTick(ServerTickEvent.Post event) {
        RuntimeStages changed = runtimeSources.takeChanges();
        if (changed != null) {
            setRuntimeDefinitions(changed.definitions(), changed.problems());
            rulesUnchecked = true;
        }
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
     * /reload. The scripts have run by now, {@code ServerEvents.loaded} of KubeJS too.
     */
    public void onServerStarted(ServerStartedEvent event) {
        if (unchecked != null) {
            Map<ResourceLocation, StageDefinition> known = lastKnown(unchecked, event.getServer());
            if (!known.isEmpty()) {
                unchecked.definitions().putAll(known);
                book.updateDatapack(known);
            }
        }
        RuntimeStages scripted = runtimeSources.takeChanges();
        if (scripted != null && !scripted.definitions().isEmpty()) {
            setRuntimeDefinitions(scripted.definitions(), scripted.problems());
        } else if (book.needsRunningServer()) {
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
        RefusedMachines.rulesHaveChanged();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Extensions.effects().enforceLocks(player);
        }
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
