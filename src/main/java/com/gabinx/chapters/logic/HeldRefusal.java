package com.gabinx.chapters.logic;

import org.jetbrains.annotations.Nullable;

/**
 * The last refusal of a machine that would ask again on every tick. It stands as long as the machine holds the same
 * recipe and nothing that the answer depends on has changed. Compared by identity: a machine makes a new result, and a
 * reload a new index.
 */
public final class HeldRefusal {
    private boolean held;
    @Nullable
    private Object recipe;
    @Nullable
    private Object result;
    @Nullable
    private Object locks;
    private int revision;

    public boolean stands(@Nullable Object recipe, Object result, Object locks, int revision) {
        return held
                && this.revision == revision
                && this.locks == locks
                && this.recipe == recipe
                && this.result == result;
    }

    /** @param revision read before the question was asked, so that a change in between is not missed */
    public void hold(@Nullable Object recipe, Object result, Object locks, int revision) {
        this.held = true;
        this.recipe = recipe;
        this.result = result;
        this.locks = locks;
        this.revision = revision;
    }
}
