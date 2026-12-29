package com.gabinx.chapters.authoring.importer;

import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Which stages open something: any one of these groups, with all the stages of the group. No group: it is never open.
 * An empty group: it is always open.
 */
record Needs(List<Set<Identifier>> groups) {
    /** Above this, the stage files would be longer than what a person can check. */
    static final int MAX_GROUPS = 32;

    static final Needs NOTHING = new Needs(List.of(Set.of()));
    static final Needs IMPOSSIBLE = new Needs(List.of());

    static Needs of(Identifier stage) {
        return new Needs(List.of(Set.of(stage)));
    }

    boolean isNothing() {
        return groups.stream().anyMatch(Set::isEmpty);
    }

    Needs or(Needs other) {
        List<Set<Identifier>> both = new ArrayList<>(groups);
        both.addAll(other.groups);
        return new Needs(shortest(both));
    }

    Needs and(Needs other) {
        List<Set<Identifier>> pairs = new ArrayList<>();
        for (Set<Identifier> one : groups) {
            for (Set<Identifier> two : other.groups) {
                Set<Identifier> pair = new LinkedHashSet<>(one);
                pair.addAll(two);
                pairs.add(pair);
            }
        }
        return new Needs(shortest(pairs));
    }

    /** Without the groups that ask for more than another one. */
    private static List<Set<Identifier>> shortest(List<Set<Identifier>> groups) {
        List<Set<Identifier>> kept = new ArrayList<>();
        for (Set<Identifier> group : new LinkedHashSet<>(groups)) {
            boolean covered = groups.stream().anyMatch(other -> other.size() < group.size() && group.containsAll(other));
            if (!covered) {
                kept.add(group);
            }
        }
        return kept;
    }
}
