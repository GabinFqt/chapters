package com.gabinx.chapters.logic;

import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Finds stages that name others in a way that cannot work. It needs every stage, those of files and of scripts: one can
 * name the other.
 */
public final class StageRuleCheck {
    private StageRuleCheck() {
    }

    public static void check(Map<Identifier, StageDefinition> all, StageProblems problems) {
        for (StageDefinition stage : all.values()) {
            Consumer<String> out = problems.forStage(stage.id());
            for (Identifier required : stage.requires()) {
                if (!all.containsKey(required)) {
                    out.accept("requires '" + required + "', which no file or script defines");
                }
            }
            List<Identifier> loop = loopFrom(stage.id(), all);
            if (!loop.isEmpty()) {
                out.accept("requires itself, so nobody can get it: "
                        + loop.stream().map(Identifier::toString).collect(Collectors.joining(" > ")));
            }
            Set<Identifier> with = new LinkedHashSet<>();
            stage.content().values().forEach(entries -> entries.listed().forEach(entry -> with.addAll(entry.options().with())));
            for (Identifier other : with) {
                if (other.equals(stage.id())) {
                    out.accept(EntryOptions.WITH_STAGES + " names the stage itself, which is always needed");
                } else if (!all.containsKey(other)) {
                    out.accept(EntryOptions.WITH_STAGES + " names '" + other + "', which no file or script defines");
                }
            }
        }
    }

    /** Said for each load: the file still looks right, and nothing in the game shows that nobody reads it. */
    public static void checkReplaced(StageBook book, StageProblems problems) {
        for (Identifier stage : book.replacedFiles()) {
            problems.add(stage, "a script defines this stage too, and only the script counts: what the file alone locks is"
                    + " open. Keep one of the two, or give them different ids");
        }
    }

    /** The way from a stage back to itself along {@code requires}, or an empty list. */
    private static List<Identifier> loopFrom(Identifier start, Map<Identifier, StageDefinition> all) {
        List<Identifier> path = new ArrayList<>(List.of(start));
        return leadsTo(start, start, all, new HashSet<>(), path) ? path : List.of();
    }

    private static boolean leadsTo(
            Identifier from,
            Identifier target,
            Map<Identifier, StageDefinition> all,
            Set<Identifier> seen,
            List<Identifier> path) {
        StageDefinition stage = all.get(from);
        if (stage == null) {
            return false;
        }
        for (Identifier required : stage.requires()) {
            path.add(required);
            if (required.equals(target) || seen.add(required) && leadsTo(required, target, all, seen, path)) {
                return true;
            }
            path.removeLast();
        }
        return false;
    }
}
