package com.gabinx.chapters.stage;

import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * The block entity that ticks now, for {@link GenericGate}. {@link ServerState} holds it, and only the thread that ticks
 * the server uses it: for any other thread nothing ticks, and what it asks for here changes nothing.
 */
final class TickingMachine {
    /** Other threads read it too, without a lock: whatever they see, it is never themselves. */
    @Nullable
    private Thread thread;
    /** Whether any lookup can be refused in this tick. */
    private boolean active;
    @Nullable
    private BlockEntity machine;

    /** At the start of each server tick, on the thread that runs it. */
    void beginTick(boolean anythingToRefuse) {
        thread = Thread.currentThread();
        active = anythingToRefuse;
        machine = null;
    }

    boolean isWatching() {
        return thread == Thread.currentThread() && active;
    }

    /** @param next {@code null} when lookups belong to no machine */
    void set(@Nullable BlockEntity next) {
        if (thread == Thread.currentThread()) {
            machine = next;
        }
    }

    @Nullable
    BlockEntity get() {
        return thread == Thread.currentThread() ? machine : null;
    }
}
