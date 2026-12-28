package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

/**
 * Which stages lock each content id: per {@link ContentKind} the whole set, and one more map for each of its
 * {@link ContentKind#clientFlags()} with only the stages that enable the flag. Immutable, and shared as it is between
 * the server book, the payload and the client mirror.
 */
public final class LockIndex {
    /** One slot for the whole set, then one per restriction. A flat array, so a lookup costs one array read. */
    private static final int SLOTS_PER_KIND = 1 + Restriction.values().length;

    public static final LockIndex EMPTY = new Builder().build();

    /** {@code null} where the kind does not list the flag apart. */
    private final Map<ResourceLocation, Set<ResourceLocation>>[] slots;

    private LockIndex(Map<ResourceLocation, Set<ResourceLocation>>[] slots) {
        this.slots = slots;
    }

    /** Content id → every stage that lists it. */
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

    /** This index without the kinds that clients never get, so that an integrated server hides them too. */
    public LockIndex forClients() {
        Builder builder = new Builder();
        for (ContentKind kind : ContentKind.values()) {
            if (kind.isSentToClients()) {
                System.arraycopy(slots, slot(kind), builder.slots, slot(kind), SLOTS_PER_KIND);
            }
        }
        return builder.build();
    }

    private static int slot(ContentKind kind) {
        return kind.ordinal() * SLOTS_PER_KIND;
    }

    private static int slot(ContentKind kind, Restriction flag) {
        return slot(kind) + 1 + flag.ordinal();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof LockIndex index && Arrays.equals(slots, index.slots);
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
        @SuppressWarnings("unchecked")
        private final Map<ResourceLocation, Set<ResourceLocation>>[] slots =
                new Map[ContentKind.values().length * SLOTS_PER_KIND];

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

        public LockIndex build() {
            return new LockIndex(slots.clone());
        }
    }
}
