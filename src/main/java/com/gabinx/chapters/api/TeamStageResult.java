package com.gabinx.chapters.api;

/**
 * Answer of {@link ChaptersAPI#addTeamStage}. The three names are part of the stable API: other mods read them by name,
 * so none is added or renamed in 2.x.
 */
public enum TeamStageResult {
    /** The stage was not there and now is. */
    ADDED,
    /** The stage was already there. Nothing changed. */
    ALREADY_PRESENT,
    /** Nothing was stored: no team has this id and no online player does, or a listener refused the change. */
    UNAVAILABLE
}
