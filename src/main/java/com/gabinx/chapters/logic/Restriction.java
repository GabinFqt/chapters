package com.gabinx.chapters.logic;

import org.jetbrains.annotations.Nullable;

/**
 * Individual lock behaviours that can be toggled per stage entry. The JSON / KubeJS key of each says what is
 * <em>activated</em> while the content stays locked. A new constant is parsed, checked and merged without any other
 * change.
 */
public enum Restriction {
    PICKUP("preventPickup"),
    INVENTORY("dropFromInventory"),
    CRAFT("preventCraft"),
    JEI("hideInJei"),
    TRANSFER("preventTransfer"),
    TRAVEL("preventTravel"),
    USE("preventUse"),
    /** Narrows {@link #CRAFT}: a lock that leaves the grid open leaves the stations open. */
    STATION("preventStationCraft", CRAFT);

    private final String key;
    private final int mask;

    Restriction(String key) {
        this(key, null);
    }

    Restriction(String key, @Nullable Restriction narrows) {
        this.key = key;
        this.mask = bit() | (narrows == null ? 0 : narrows.mask);
    }

    public String key() {
        return key;
    }

    int bit() {
        return 1 << ordinal();
    }

    /** Its own bit and those of the restrictions it narrows: it is active when all of them are set. */
    int mask() {
        return mask;
    }
}
