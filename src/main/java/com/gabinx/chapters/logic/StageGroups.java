package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.AbstractSet;
import java.util.Arrays;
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
public final class StageGroups extends AbstractSet<ResourceLocation> {
    private final ResourceLocation[] stages;
    /** For each stage, the others a player needs next to it. */
    private final ResourceLocation[][] with;

    private StageGroups(ResourceLocation[] stages, ResourceLocation[][] with) {
        this.stages = stages;
        this.with = with;
    }

    /** @param withOf stage → the others it needs. The result is a plain set when none needs any */
    public static Set<ResourceLocation> of(Map<ResourceLocation, Set<ResourceLocation>> withOf) {
        if (withOf.values().stream().allMatch(Set::isEmpty)) {
            return Set.copyOf(withOf.keySet());
        }
        Map<ResourceLocation, Set<ResourceLocation>> sorted = new TreeMap<>(withOf);
        ResourceLocation[][] with = sorted.values().stream()
                .map(others -> new TreeSet<>(others).toArray(ResourceLocation[]::new))
                .toArray(ResourceLocation[][]::new);
        return new StageGroups(sorted.keySet().toArray(ResourceLocation[]::new), with);
    }

    boolean isLockedFor(Set<ResourceLocation> owned) {
        for (int i = 0; i < stages.length; i++) {
            if (owned.contains(stages[i]) && ownsAll(with[i], owned)) {
                return false;
            }
        }
        return true;
    }

    private static boolean ownsAll(ResourceLocation[] needed, Set<ResourceLocation> owned) {
        for (ResourceLocation stage : needed) {
            if (!owned.contains(stage)) {
                return false;
            }
        }
        return true;
    }

    /** What a player needs next to {@code stage} for that stage to open the content. */
    public Set<ResourceLocation> with(ResourceLocation stage) {
        int i = Arrays.binarySearch(stages, stage);
        return i < 0 ? Set.of() : new LinkedHashSet<>(List.of(with[i]));
    }

    /** Every group of stages that opens the content. */
    static List<Set<ResourceLocation>> groups(Set<ResourceLocation> defining) {
        return defining.stream().map(stage -> {
            Set<ResourceLocation> group = new LinkedHashSet<>(Set.of(stage));
            if (defining instanceof StageGroups groups) {
                group.addAll(groups.with(stage));
            }
            return group;
        }).toList();
    }

    /** The stages of every group that the player still lacks. */
    Set<ResourceLocation> missing(Set<ResourceLocation> owned) {
        Set<ResourceLocation> missing = new LinkedHashSet<>();
        groups(this).forEach(missing::addAll);
        missing.removeAll(owned);
        return missing;
    }

    /** Whether both sets lock for the same players. {@code equals} only compares the stages. */
    public static boolean sameLocks(Set<ResourceLocation> one, Set<ResourceLocation> other) {
        if (one instanceof StageGroups a && other instanceof StageGroups b) {
            return Arrays.equals(a.stages, b.stages) && Arrays.deepEquals(a.with, b.with);
        }
        return !(one instanceof StageGroups) && !(other instanceof StageGroups) && one.equals(other);
    }

    @Override
    public boolean contains(Object stage) {
        return stage instanceof ResourceLocation && Arrays.asList(stages).contains(stage);
    }

    @Override
    public Iterator<ResourceLocation> iterator() {
        return List.of(stages).iterator();
    }

    @Override
    public int size() {
        return stages.length;
    }
}
