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
    /** What could not be read, by source: the whole of it, or some of its stages. One line each. */
    private final Map<Object, List<String>> unreadable = new LinkedHashMap<>();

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
        return unreadable.values().stream().flatMap(List::stream).toList();
    }

    private void accept(Object source, RuntimeStages now) {
        RuntimeStages before = known.get(source);
        List<StageDefinition> definitions = new ArrayList<>(now.definitions());
        List<String> lines = new ArrayList<>();
        now.unreadable().forEach((id, error) -> {
            StageDefinition last = before == null ? null : before.definitions().stream()
                    .filter(stage -> stage.id().equals(id)).findFirst().orElse(null);
            if (last != null) {
                definitions.add(last);
            }
            String line = id + (last != null ? " (keeps the definition it had): " : " (what it locks is open): ") + error;
            logOnce(source, line, error);
            lines.add(line);
        });
        known.put(source, new RuntimeStages(definitions, now.problems()));
        if (lines.isEmpty()) {
            unreadable.remove(source);
        } else {
            unreadable.put(source, lines);
        }
    }

    private void refuse(Object source, String name, Throwable error) {
        String line = "all stages of " + name + " (they stay as they were): " + error;
        logOnce(source, line, error);
        unreadable.put(source, List.of(line));
    }

    private void logOnce(Object source, String line, Throwable error) {
        if (!unreadable.getOrDefault(source, List.of()).contains(line)) {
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
        return new RuntimeStages(definitions, problems, unreadable);
    }
}
