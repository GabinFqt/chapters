package com.gabinx.chapters.logic;

import net.minecraft.resources.Identifier;

import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The stages that list one content, when at least one of them opens it only together with others
 * ({@code withStages}). As a set it holds the stages that list the content, like the plain set every other content has,
 * and {@link LockRules} knows the difference. Two of them are equal as sets when they list the same stages: compare the
 * groups with {@link #sameLocks}.
 * <p>
 * A check walks the groups, whose size is what the pack wrote for this one content.
 */
public final class StageGroups extends AbstractSet<Identifier> {
    private final Identifier[] stages;
    /** For each stage, the others a player needs next to it. */
    private final Identifier[][] with;

    private StageGroups(Identifier[] stages, Identifier[][] with) {
        this.stages = stages;
        this.with = with;
    }

    /** @param withOf stage → the others it needs. The result is a plain set when none needs any */
    public static Set<Identifier> of(Map<Identifier, Set<Identifier>> withOf) {
        if (withOf.values().stream().allMatch(Set::isEmpty)) {
            return Set.copyOf(withOf.keySet());
        }
        Map<Identifier, Set<Identifier>> sorted = new TreeMap<>(withOf);
        Identifier[][] with = sorted.values().stream()
                .map(others -> new TreeSet<>(others).toArray(Identifier[]::new))
                .toArray(Identifier[][]::new);
        return new StageGroups(sorted.keySet().toArray(Identifier[]::new), with);
    }

    boolean isLockedFor(Set<Identifier> owned) {
        for (int i = 0; i < stages.length; i++) {
            if (owned.contains(stages[i]) && ownsAll(with[i], owned)) {
                return false;
            }
        }
        return true;
    }

    private static boolean ownsAll(Identifier[] needed, Set<Identifier> owned) {
        for (Identifier stage : needed) {
            if (!owned.contains(stage)) {
                return false;
            }
        }
        return true;
    }

    /** What a player needs next to {@code stage} for that stage to open the content. */
    public Set<Identifier> with(Identifier stage) {
        int i = Arrays.binarySearch(stages, stage);
        return i < 0 ? Set.of() : new LinkedHashSet<>(List.of(with[i]));
    }

    /** Every group of stages that opens the content, or of those still to get for {@link #missing}. */
    static List<Set<Identifier>> groups(Set<Identifier> defining) {
        if (defining instanceof Missing missing) {
            return missing.ways;
        }
        return defining.stream().map(stage -> {
            Set<Identifier> group = new LinkedHashSet<>(Set.of(stage));
            if (defining instanceof StageGroups groups) {
                group.addAll(groups.with(stage));
            }
            return group;
        }).toList();
    }

    /** What the player still lacks of every group. A way that takes more than another one is left out. */
    Set<Identifier> missing(Set<Identifier> owned) {
        List<Set<Identifier>> all = groups(this);
        all.forEach(way -> way.removeAll(owned));
        List<Set<Identifier>> shortest = new ArrayList<>();
        for (Set<Identifier> way : all) {
            if (!shortest.contains(way) && all.stream().noneMatch(less -> less.size() < way.size() && way.containsAll(less))) {
                shortest.add(way);
            }
        }
        return new Missing(shortest);
    }

    /** The stages to get, as one set for whoever only wants their ids, which still knows which of them go together. */
    private static final class Missing extends AbstractSet<Identifier> {
        private final List<Set<Identifier>> ways;
        private final Set<Identifier> stages = new LinkedHashSet<>();

        private Missing(List<Set<Identifier>> ways) {
            this.ways = ways.stream().map(Collections::unmodifiableSet).toList();
            ways.forEach(stages::addAll);
        }

        @Override
        public Iterator<Identifier> iterator() {
            return Collections.unmodifiableSet(stages).iterator();
        }

        @Override
        public int size() {
            return stages.size();
        }
    }

    /** Whether both sets lock for the same players. {@code equals} only compares the stages. */
    public static boolean sameLocks(Set<Identifier> one, Set<Identifier> other) {
        if (one instanceof StageGroups a && other instanceof StageGroups b) {
            return Arrays.equals(a.stages, b.stages) && Arrays.deepEquals(a.with, b.with);
        }
        return !(one instanceof StageGroups) && !(other instanceof StageGroups) && one.equals(other);
    }

    @Override
    public boolean contains(Object stage) {
        return stage instanceof Identifier && Arrays.asList(stages).contains(stage);
    }

    @Override
    public Iterator<Identifier> iterator() {
        return List.of(stages).iterator();
    }

    @Override
    public int size() {
        return stages.length;
    }
}
