package com.gabinx.chapters.logic;

/**
 * Whether a player who is already inside a locked dimension should be ejected to the Overworld.
 */
public final class DimensionGate {
    private DimensionGate() {
    }

    /**
     * Eject when the current dimension is locked and the Overworld is not (avoids a teleport loop).
     */
    public static boolean shouldEject(boolean currentLocked, boolean overworldLocked) {
        return currentLocked && !overworldLocked;
    }
}
