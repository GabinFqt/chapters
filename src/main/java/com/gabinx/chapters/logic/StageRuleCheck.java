package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collection;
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

    public static void check(Map<ResourceLocation, StageDefinition> all, StageProblems problems) {
        for (StageDefinition stage : all.values()) {
            Consumer<String> out = problems.forStage(stage.id());
            if (hasNoNamespace(stage.id())) {
                out.accept("its id has no namespace of its own, so it is really '" + stage.id()
                        + "'. Put the name of your pack in front, such as 'mypack:" + stage.id().getPath() + "'");
            }
            for (ResourceLocation required : stage.requires()) {
                if (!all.containsKey(required)) {
                    out.accept("requires '" + required + "', which no file or script defines" + namespaceHint(required, all.keySet()));
                }
            }
            List<ResourceLocation> loop = loopFrom(stage.id(), all);
            if (!loop.isEmpty()) {
                out.accept("requires itself, so nobody can get it: "
                        + loop.stream().map(ResourceLocation::toString).collect(Collectors.joining(" > ")));
            }
            Set<ResourceLocation> with = new LinkedHashSet<>();
            stage.content().values().forEach(entries -> entries.listed().forEach(entry -> with.addAll(entry.options().with())));
            for (ResourceLocation other : with) {
                if (other.equals(stage.id())) {
                    out.accept(EntryOptions.WITH_STAGES + " names the stage itself, which is always needed");
                } else if (!all.containsKey(other)) {
                    out.accept(EntryOptions.WITH_STAGES + " names '" + other + "', which no file or script defines" + namespaceHint(other, all.keySet()));
                }
            }
        }
    }

    /** The game reads {@code iron_age} as {@code minecraft:iron_age}, and nobody means that for a stage. */
    private static boolean hasNoNamespace(ResourceLocation stage) {
        return stage.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE);
    }

    /** For a stage that is not defined: that its namespace may be missing, and the stage it probably means. */
    public static String namespaceHint(ResourceLocation unknown, Collection<ResourceLocation> defined) {
        if (!hasNoNamespace(unknown)) {
            return "";
        }
        return ": an id without a namespace means '" + ResourceLocation.DEFAULT_NAMESPACE + ":'" + defined.stream()
                .filter(stage -> stage.getPath().equals(unknown.getPath()))
                .sorted()
                .findFirst()
                .map(stage -> ", so write '" + stage + "'")
                .orElse("");
    }

    /** Said for each load: the file still looks right, and nothing in the game shows that nobody reads it. */
    public static void checkReplaced(StageBook book, StageProblems problems) {
        for (ResourceLocation stage : book.replacedFiles()) {
            problems.add(stage, "a script defines this stage too, and only the script counts: what the file alone locks is"
                    + " open. Keep one of the two, or give them different ids");
        }
    }

    /** What a stage keeps away from the player cannot give it. Only plain ids: a tag may have something else to earn it with. */
    public static void checkGrants(StageBook book, StageProblems problems) {
        Set<ResourceLocation> all = book.stageIds();
        for (StageDefinition stage : book.allDefinitions().values()) {
            Set<ResourceLocation> others = new HashSet<>(all);
            others.remove(stage.id());
            stage.grants().entries().forEach((trigger, entries) -> {
                for (ContentEntry entry : entries) {
                    if (entry.by() == ContentEntry.Selector.ID && trigger.stoppedBy().stream()
                            .anyMatch(flag -> book.isRestricted(trigger.kind(), entry.id(), others, flag))) {
                        problems.add(stage.id(), StageGrants.KEY + " " + trigger.key() + ": it locks '" + entry.id()
                                + "' itself, so nobody can get it that way");
                    }
                }
            });
        }
    }

    /** Content that two stages list with different flags. Either stage opens it, but until then the flags add up. */
    public static void checkFlags(StageBook book, StageProblems problems) {
        for (FlagConflict conflict : book.flagConflicts()) {
            String what = conflict.kind().noun() + " '" + conflict.example() + "'"
                    + (conflict.count() == 1 ? "" : " and " + (conflict.count() - 1) + " more of its kind");
            problems.add(conflict.second(), "locks " + what + " with other flags than " + conflict.first()
                    + ": without both stages, whatever one of them stops is stopped, and either one opens it");
        }
    }

    /** The way from a stage back to itself along {@code requires}, or an empty list. */
    private static List<ResourceLocation> loopFrom(ResourceLocation start, Map<ResourceLocation, StageDefinition> all) {
        List<ResourceLocation> path = new ArrayList<>(List.of(start));
        return leadsTo(start, start, all, new HashSet<>(), path) ? path : List.of();
    }

    private static boolean leadsTo(
            ResourceLocation from,
            ResourceLocation target,
            Map<ResourceLocation, StageDefinition> all,
            Set<ResourceLocation> seen,
            List<ResourceLocation> path) {
        StageDefinition stage = all.get(from);
        if (stage == null) {
            return false;
        }
        for (ResourceLocation required : stage.requires()) {
            path.add(required);
            if (required.equals(target) || seen.add(required) && leadsTo(required, target, all, seen, path)) {
                return true;
            }
            path.removeLast();
        }
        return false;
    }
}
