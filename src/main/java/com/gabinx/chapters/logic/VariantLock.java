package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * A lock on some stacks of one item, as clients get it.
 *
 * @param components which stacks: see {@link EntryOptions#components()}
 * @param stages     the stages that list them, as in {@link LockIndex}
 * @param flags      what at least one of these stages enables
 * @param lootReplacement what loot gives in their place, or {@code null}. Only on the server: clients roll no loot
 */
public record VariantLock(
        String components, Set<ResourceLocation> stages, RestrictionFlags flags, @Nullable ResourceLocation lootReplacement) {
    /** On a client. */
    public VariantLock(String components, Set<ResourceLocation> stages, RestrictionFlags flags) {
        this(components, stages, flags, null);
    }

    /** By what clients get. */
    @Override
    public boolean equals(Object other) {
        return other instanceof VariantLock lock
                && components.equals(lock.components)
                && flags.equals(lock.flags)
                && StageGroups.sameLocks(stages, lock.stages);
    }

    @Override
    public int hashCode() {
        return components.hashCode();
    }
}
