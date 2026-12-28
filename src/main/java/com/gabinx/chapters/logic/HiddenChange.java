package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** What a recipe viewer has to hide, and to show again, when the hidden content changes. */
public record HiddenChange(ClientStageView.Hidden toHide, ClientStageView.Hidden toShow) {
    public static HiddenChange between(ClientStageView.Hidden before, ClientStageView.Hidden after) {
        return new HiddenChange(without(after, before), without(before, after));
    }

    private static ClientStageView.Hidden without(ClientStageView.Hidden from, ClientStageView.Hidden other) {
        Map<ContentKind, Set<ResourceLocation>> left = new EnumMap<>(ContentKind.class);
        from.ids().forEach((kind, ids) -> {
            Set<ResourceLocation> kept = new LinkedHashSet<>(ids);
            kept.removeIf(other.of(kind)::contains);
            left.put(kind, kept);
        });
        return new ClientStageView.Hidden(left);
    }
}
