package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Mistakes found in stage definitions during one load, grouped by stage so the log stays short on a big pack.
 */
public final class StageProblems {
    static final int MAX_STAGES = 20;
    static final int MAX_PER_STAGE = 5;

    private final Map<ResourceLocation, Set<String>> byStage = new LinkedHashMap<>();

    public void add(ResourceLocation stageId, String problem) {
        byStage.computeIfAbsent(stageId, k -> new LinkedHashSet<>()).add(problem);
    }

    public void addAll(StageProblems others) {
        others.byStage.forEach((stageId, problems) -> problems.forEach(problem -> add(stageId, problem)));
    }

    public Consumer<String> forStage(ResourceLocation stageId) {
        return problem -> add(stageId, problem);
    }

    public boolean isEmpty() {
        return byStage.isEmpty();
    }

    public int count() {
        return byStage.values().stream().mapToInt(Set::size).sum();
    }

    /** One header line, then one line per stage. What the caps leave out is counted, never dropped in silence. */
    public List<String> lines() {
        if (byStage.isEmpty()) {
            return List.of();
        }
        int total = count();
        List<String> lines = new ArrayList<>();
        lines.add("Stage definitions: " + total + (total == 1 ? " problem in " : " problems in ")
                + byStage.size() + (byStage.size() == 1 ? " stage" : " stages"));
        for (Map.Entry<ResourceLocation, Set<String>> entry : byStage.entrySet()) {
            if (lines.size() > MAX_STAGES) {
                lines.add("  and " + (byStage.size() - MAX_STAGES) + " more stages");
                break;
            }
            Set<String> problems = entry.getValue();
            String shown = String.join("; ", problems.stream().limit(MAX_PER_STAGE).toList());
            int hidden = problems.size() - MAX_PER_STAGE;
            lines.add("  " + entry.getKey() + ": " + shown + (hidden > 0 ? "; and " + hidden + " more" : ""));
        }
        return lines;
    }
}
