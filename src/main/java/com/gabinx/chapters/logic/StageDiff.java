package com.gabinx.chapters.logic;

import net.minecraft.resources.Identifier;

import java.util.LinkedHashSet;
import java.util.Set;

/** What one player gained and lost between two sets of stages. */
public record StageDiff(Set<Identifier> added, Set<Identifier> removed) {
    public static StageDiff between(Set<Identifier> before, Set<Identifier> after) {
        return new StageDiff(minus(after, before), minus(before, after));
    }

    private static Set<Identifier> minus(Set<Identifier> from, Set<Identifier> without) {
        Set<Identifier> left = new LinkedHashSet<>(from);
        left.removeAll(without);
        return left;
    }
}
