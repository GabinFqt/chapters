package com.gabinx.chapters.logic;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Individual lock behaviours that can be toggled per stage entry. The JSON / KubeJS key of each says what is
 * <em>activated</em> while the content stays locked. A new constant is parsed, checked and merged without any other
 * change.
 */
public enum Restriction {
    PICKUP("preventPickup"),
    INVENTORY("dropFromInventory"),
    CRAFT("preventCraft"),
    /** Hidden in JEI and EMI. {@code hideInJei} is its first name, which stage files may keep. */
    JEI("hideInViewers", "hideInJei", null),
    TRANSFER("preventTransfer"),
    TRAVEL("preventTravel"),
    USE("preventUse"),
    /** Narrows {@link #CRAFT}: a lock that leaves the grid open leaves the stations open. */
    STATION("preventStationCraft", null, CRAFT),
    PLACE("preventPlace"),
    BREAK("preventBreak"),
    INTERACT("preventInteract"),
    OPEN("preventOpen");

    private final String key;
    @Nullable
    private final String oldKey;
    private final int mask;

    Restriction(String key) {
        this(key, null, null);
    }

    Restriction(String key, @Nullable String oldKey, @Nullable Restriction narrows) {
        this.key = key;
        this.oldKey = oldKey;
        this.mask = bit() | (narrows == null ? 0 : narrows.mask);
    }

    public String key() {
        return key;
    }

    /** Every key that sets it, the current one first. */
    public List<String> keys() {
        return oldKey == null ? List.of(key) : List.of(key, oldKey);
    }

    int bit() {
        return 1 << ordinal();
    }

    /** Its own bit and those of the restrictions it narrows: it is active when all of them are set. */
    int mask() {
        return mask;
    }
}
