package com.gabinx.chapters.stage;

import com.gabinx.chapters.api.extension.StageSource;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.gabinx.chapters.logic.StageProblems;
import com.google.gson.JsonParseException;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** The stages of one server that no stage file defines, and which of their sources has changed. */
final class RuntimeSources {
    /** What each source last gave. The key is the source. */
    private final Map<Object, StageManager.RuntimeStages> known = new LinkedHashMap<>();
    private final Map<StageSource, Integer> revisions = new HashMap<>();

    /** Every stage of every source when one of them changed since the last call, else {@code null}. Runs on each tick. */
    @Nullable
    StageManager.RuntimeStages takeChanges() {
        boolean changed = false;
        for (Supplier<StageManager.RuntimeStages> scripts : Extensions.scripts()) {
            StageManager.RuntimeStages now = scripts.get();
            if (now != null) {
                known.put(scripts, now);
                changed = true;
            }
        }
        for (StageSource source : Extensions.sources()) {
            int revision = source.revision();
            Integer before = revisions.get(source);
            if (before == null || before != revision) {
                revisions.put(source, revision);
                known.put(source, read(source));
                changed = true;
            }
        }
        return changed ? all() : null;
    }

    private StageManager.RuntimeStages all() {
        List<StageDefinition> definitions = new ArrayList<>();
        StageProblems problems = new StageProblems();
        for (StageManager.RuntimeStages stages : known.values()) {
            definitions.addAll(stages.definitions());
            problems.addAll(stages.problems());
        }
        return new StageManager.RuntimeStages(definitions, problems);
    }

    private static StageManager.RuntimeStages read(StageSource source) {
        List<StageDefinition> definitions = new ArrayList<>();
        StageProblems problems = new StageProblems();
        source.stages().forEach((id, json) -> {
            // One bad stage must not take the others down with it.
            try {
                StageJsonCheck.check(json, problems.forStage(id));
                definitions.add(StageDefinition.fromJson(id, json));
            } catch (JsonParseException e) {
                problems.add(id, "is left out: " + e.getMessage());
            }
        });
        return new StageManager.RuntimeStages(definitions, problems);
    }
}
