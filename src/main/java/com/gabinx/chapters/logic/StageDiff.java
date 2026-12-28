package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashSet;
import java.util.Set;

/** What one player gained and lost between two sets of stages. */
public record StageDiff(Set<ResourceLocation> added, Set<ResourceLocation> removed) {
    public static StageDiff between(Set<ResourceLocation> before, Set<ResourceLocation> after) {
        return new StageDiff(minus(after, before), minus(before, after));
    }

    private static Set<ResourceLocation> minus(Set<ResourceLocation> from, Set<ResourceLocation> without) {
        Set<ResourceLocation> left = new LinkedHashSet<>(from);
        left.removeAll(without);
        return left;
    }
}
