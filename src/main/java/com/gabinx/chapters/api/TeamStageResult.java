package com.gabinx.chapters.api;


/**
 * Answer of {@link ChaptersAPI#addTeamStage}. The three names are part of the stable API: other mods read them by name,
 * so none is added or renamed before the next major version.
 */
public enum TeamStageResult {
    /** The stage was not there and now is. */
    ADDED,
    /** The stage was already there. Nothing changed. */
    ALREADY_PRESENT,
    /**
     * Nothing was stored, and it can work later: no team has this id and no online player does, a listener refused the
     * change, or the stage {@code requires} one that the team lacks. The log says which one for the last case.
     */
    UNAVAILABLE
}
