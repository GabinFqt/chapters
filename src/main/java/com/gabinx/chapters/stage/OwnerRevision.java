package com.gabinx.chapters.stage;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * A number that moves each time the stages of somebody change, online or not, and each time a machine gets an owner. A
 * machine that was refused compares it instead of asking again, and {@link RefusedMachines} wakes those that no longer
 * tick. It moves too often rather than too rarely: one more question costs a few lookups, one that is missing keeps the
 * machine stopped.
 */
public final class OwnerRevision {
    private static final ServerState.Part<AtomicInteger> REVISION = ServerState.part(AtomicInteger::new);

    private OwnerRevision() {
    }

    public static int now() {
        return REVISION.get().get();
    }

    public static void next() {
        REVISION.get().incrementAndGet();
        RefusedMachines.stagesMayHaveChanged();
    }
}
