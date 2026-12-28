package com.gabinx.chapters.logic;

/** Whose stages count for a machine that no player is known to have placed. */
public enum UnknownOwner {
    /** Nobody's: it crafts everything. */
    ALLOW,
    /** Those of the nearest player when the machine is placed or first used, who owns it from then on. */
    NEAREST_PLAYER
}
