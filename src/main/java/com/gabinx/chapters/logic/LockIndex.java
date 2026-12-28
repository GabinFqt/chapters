package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which stages lock each content id: per {@link ContentKind} the whole set, and one more map for each of its
 * {@link ContentKind#clientFlags()} with only the stages that enable the flag. The locks on some stacks of an item are
 * apart, in {@link #variants()}. Immutable, and shared as it is between the server book, the payload and the client
 * mirror.
 */
public final class LockIndex {
    /** One slot for the whole set, then one per restriction. A flat array, so a lookup costs one array read. */
    private static final int SLOTS_PER_KIND = 1 + Restriction.values().length;

    public static final LockIndex EMPTY = new Builder().build();

    /** {@code null} where the kind does not list the flag apart. */
    private final Map<ResourceLocation, Set<ResourceLocation>>[] slots;
    private final Map<ResourceLocation, List<VariantLock>> variants;

    private LockIndex(
            Map<ResourceLocation, Set<ResourceLocation>>[] slots, Map<ResourceLocation, List<VariantLock>> variants) {
        this.slots = slots;
        this.variants = variants;
    }

    /** Content id → every stage that lists it. {@link LockRules} says what a player needs of them. */
    public Map<ResourceLocation, Set<ResourceLocation>> stages(ContentKind kind) {
        return slots[slot(kind)];
    }

    /**
     * Content id → the stages that list it with {@code flag} on. Ids without any such stage are left out.
     *
     * @throws IllegalArgumentException when the flag is not one of the kind's {@link ContentKind#clientFlags()}
     */
    public Map<ResourceLocation, Set<ResourceLocation>> stages(ContentKind kind, Restriction flag) {
        Map<ResourceLocation, Set<ResourceLocation>> stages = slots[slot(kind, flag)];
        if (stages == null) {
            throw new IllegalArgumentException(kind + " does not list " + flag + " in its client flags");
        }
        return stages;
    }

    /** Item id → the locks on some of its stacks. Nearly always empty. */
    public Map<ResourceLocation, List<VariantLock>> variants() {
        return variants;
    }

    /** The content of one kind that a stage opens only together with others. */
    public Map<ResourceLocation, StageGroups> groups(ContentKind kind) {
        Map<ResourceLocation, StageGroups> found = new LinkedHashMap<>();
        stages(kind).forEach((id, stages) -> {
            if (stages instanceof StageGroups groups) {
                found.put(id, groups);
            }
        });
        return found;
    }

    /** This index without the kinds that clients never get, so that an integrated server hides them too. */
    public LockIndex forClients() {
        Builder builder = new Builder();
        for (ContentKind kind : ContentKind.values()) {
            if (kind.isSentToClients()) {
                System.arraycopy(slots, slot(kind), builder.slots, slot(kind), SLOTS_PER_KIND);
            }
        }
        return builder.putVariants(variants).build();
    }

    private static int slot(ContentKind kind) {
        return kind.ordinal() * SLOTS_PER_KIND;
    }

    private static int slot(ContentKind kind, Restriction flag) {
        return slot(kind) + 1 + flag.ordinal();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof LockIndex index
                && Arrays.equals(slots, index.slots)
                && variants.equals(index.variants)
                && Arrays.stream(ContentKind.values()).allMatch(kind -> hasSameGroups(index, kind));
    }

    /** The sets above are equal when they hold the same stages, also when only one of them asks for all of them. */
    private boolean hasSameGroups(LockIndex other, ContentKind kind) {
        Map<ResourceLocation, StageGroups> mine = groups(kind);
        Map<ResourceLocation, StageGroups> others = other.groups(kind);
        return mine.keySet().equals(others.keySet())
                && mine.entrySet().stream().allMatch(e -> StageGroups.sameLocks(e.getValue(), others.get(e.getKey())));
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(slots);
    }

    /**
     * Wraps the maps it is given instead of copying them, so the caller must not change them afterwards:
     * {@link Map#copyOf} probes very slowly on tens of thousands of ids that share a prefix.
     */
    public static final class Builder {
        @SuppressWarnings({"unchecked", "rawtypes"})
        private final Map<ResourceLocation, Set<ResourceLocation>>[] slots =
                new Map[ContentKind.values().length * SLOTS_PER_KIND];
        private Map<ResourceLocation, List<VariantLock>> variants = Map.of();

        public Builder() {
            for (ContentKind kind : ContentKind.values()) {
                slots[slot(kind)] = Map.of();
                for (Restriction flag : kind.clientFlags()) {
                    slots[slot(kind, flag)] = Map.of();
                }
            }
        }

        public Builder put(ContentKind kind, Map<ResourceLocation, Set<ResourceLocation>> stages) {
            slots[slot(kind)] = Collections.unmodifiableMap(stages);
            return this;
        }

        public Builder put(ContentKind kind, Restriction flag, Map<ResourceLocation, Set<ResourceLocation>> stages) {
            slots[slot(kind, flag)] = Collections.unmodifiableMap(stages);
            return this;
        }

        public Builder putVariants(Map<ResourceLocation, List<VariantLock>> locks) {
            variants = Collections.unmodifiableMap(locks);
            return this;
        }

        public LockIndex build() {
            return new LockIndex(slots.clone(), variants);
        }
    }
}
