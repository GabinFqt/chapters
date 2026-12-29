package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.api.extension.StageSource;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.gabinx.chapters.logic.StageProblems;
import com.gabinx.chapters.stage.StageManager.RuntimeStages;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The stages of one server that no stage file defines, and which of their sources has changed. Sources are the code of
 * scripts and other mods, asked in the tick of the server: whatever one of them throws is caught here, and its stages stay
 * as they last were.
 */
final class RuntimeSources {
    /** What each source last gave. The key is the source. */
    private final Map<Object, RuntimeStages> known = new LinkedHashMap<>();
    private final Map<StageSource, Integer> revisions = new HashMap<>();
    /** What could not be read, by source: the whole of it, or some of its stages. */
    private final Map<Object, List<Unreadable>> unreadable = new LinkedHashMap<>();
    /** What the world remembers of the scripts, {@code null} while there is no world. */
    private final Supplier<KnownStages> world;
    @Nullable
    private BrokenScripts brokenScripts;

    /** @param open whether no earlier definition took its place, so that what it locks is open */
    private record Unreadable(String line, boolean open) {
    }

    /**
     * Scripts of the last load that failed.
     *
     * @param errors one line each
     * @param kept   the stages that no script defines now and that have their last definition
     * @param open   whether the world has never seen the scripts work: stages can be missing, and nobody knows which
     */
    record BrokenScripts(List<String> errors, List<ResourceLocation> kept, boolean open) {
    }

    RuntimeSources(Supplier<KnownStages> world) {
        this.world = world;
    }

    /** Every stage of every source when one of them changed since the last call, else {@code null}. Runs on each tick. */
    @Nullable
    RuntimeStages takeChanges() {
        return takeChanges(Extensions.scripts(), Extensions.sources());
    }

    @Nullable
    RuntimeStages takeChanges(Collection<Supplier<RuntimeStages>> scripts, Collection<StageSource> sources) {
        boolean changed = false;
        for (Supplier<RuntimeStages> script : scripts) {
            try {
                RuntimeStages now = script.get();
                if (now != null) {
                    accept(script, now);
                    changed = true;
                }
            } catch (RuntimeException | LinkageError | StackOverflowError e) {
                refuse(script, "the scripts", e);
            }
        }
        for (StageSource source : sources) {
            changed |= readIfChanged(source);
        }
        return changed ? all() : null;
    }

    private boolean readIfChanged(StageSource source) {
        int revision;
        try {
            revision = source.revision();
        } catch (RuntimeException | LinkageError e) {
            revisions.remove(source);
            refuse(source, source.getClass().getName(), e);
            return false;
        }
        Integer before = revisions.put(source, revision);
        if (before != null && before == revision) {
            return false;
        }
        try {
            accept(source, read(source));
            return true;
        } catch (RuntimeException | LinkageError | StackOverflowError e) {
            refuse(source, source.getClass().getName(), e);
            return false;
        }
    }

    /** For the operators. The log has the same lines, with where each error comes from. */
    List<String> unreadable() {
        return unreadable.values().stream().flatMap(List::stream).map(Unreadable::line).toList();
    }

    /** Those of {@link #unreadable} that open locks. */
    List<String> unreadableAndOpen() {
        return unreadable.values().stream().flatMap(List::stream).filter(Unreadable::open).map(Unreadable::line).toList();
    }

    @Nullable
    BrokenScripts brokenScripts() {
        return brokenScripts;
    }

    private void accept(Object source, RuntimeStages now) {
        RuntimeStages before = known.get(source);
        KnownStages remembered = now.scripts() == null ? null : world.get();
        List<StageDefinition> definitions = new ArrayList<>(now.definitions());
        List<Unreadable> lines = new ArrayList<>();
        now.unreadable().forEach((id, error) -> {
            StageDefinition last = before == null ? null : before.definitions().stream()
                    .filter(stage -> stage.id().equals(id)).findFirst().orElse(null);
            if (last == null && remembered != null) {
                last = remembered.script(id).orElse(null);
            }
            if (last != null) {
                definitions.add(last);
            }
            String line = id + (last != null ? " (keeps the definition it had): " : " (what it locks is open): ") + error;
            logOnce(source, line, error);
            lines.add(new Unreadable(line, last == null));
        });
        if (now.scripts() != null) {
            keepMissing(now, remembered, definitions);
        }
        known.put(source, new RuntimeStages(definitions, now.problems()));
        if (lines.isEmpty()) {
            unreadable.remove(source);
        } else {
            unreadable.put(source, lines);
        }
    }

    /**
     * A script that fails defines nothing after its error, and nothing at all with a typo in it. Its stages have the
     * definitions that they last had in this world, like those of a broken file.
     */
    private void keepMissing(
            RuntimeStages now, @Nullable KnownStages remembered, List<StageDefinition> definitions) {
        List<String> errors = now.scripts().errors();
        List<ResourceLocation> kept = new ArrayList<>();
        if (remembered != null) {
            if (!errors.isEmpty()) {
                remembered.scriptIds().stream()
                        .filter(id -> !now.scripts().files().containsKey(id) && !now.unreadable().containsKey(id))
                        .sorted()
                        .forEach(id -> remembered.script(id).ifPresent(last -> {
                            definitions.add(last);
                            kept.add(id);
                        }));
            }
            remembered.replaceScripts(now.scripts().files(), now.unreadable().keySet(), !errors.isEmpty());
        }
        BrokenScripts broken = errors.isEmpty() ? null
                : new BrokenScripts(errors, List.copyOf(kept), remembered == null || !remembered.scriptsKnown());
        if (broken != null && !broken.equals(brokenScripts)) {
            Chapters.LOGGER.error("KubeJS server scripts failed to load. {}:\n- {}", broken.open()
                    ? "This world has never seen them work, so stages may be missing, and WHAT THEY LOCK IS OPEN"
                    : kept.isEmpty() ? "No stage that this world knew is missing"
                    : "These stages keep their previous definition: " + kept, String.join("\n- ", errors));
        }
        brokenScripts = broken;
    }

    private void refuse(Object source, String name, Throwable error) {
        boolean open = !known.containsKey(source);
        String line = "all stages of " + name + (open ? " (what they lock is open): " : " (they stay as they were): ") + error;
        logOnce(source, line, error);
        unreadable.put(source, List.of(new Unreadable(line, open)));
    }

    private void logOnce(Object source, String line, Throwable error) {
        if (unreadable.getOrDefault(source, List.of()).stream().noneMatch(told -> told.line().equals(line))) {
            Chapters.LOGGER.error("Could not read {}", line, error);
        }
    }

    private RuntimeStages all() {
        List<StageDefinition> definitions = new ArrayList<>();
        StageProblems problems = new StageProblems();
        for (RuntimeStages stages : known.values()) {
            definitions.addAll(stages.definitions());
            problems.addAll(stages.problems());
        }
        return new RuntimeStages(definitions, problems);
    }

    private static RuntimeStages read(StageSource source) {
        List<StageDefinition> definitions = new ArrayList<>();
        StageProblems problems = new StageProblems();
        Map<ResourceLocation, Throwable> unreadable = new LinkedHashMap<>();
        source.stages().forEach((id, json) -> {
            try {
                StageJsonCheck.check(json, problems.forStage(id));
                definitions.add(StageDefinition.fromJson(id, json));
            } catch (RuntimeException e) {
                unreadable.put(id, e);
            }
        });
        return new RuntimeStages(definitions, problems, unreadable, null);
    }
}
