package com.gabinx.chapters.logic;

/**
 * How many things to hand over in one call to something slow, so that the call ends within a time budget. The first call
 * is a guess. The next ones follow what the calls before have cost on this machine.
 */
public final class BatchSize {
    /** How much the last call counts against those before it. One call may meet the garbage collector. */
    private static final double WEIGHT_OF_LAST = 0.5;

    private final int smallest;
    private double nanosEach = -1;

    /** @param smallest size of the first call, and of any call however little time is left, so that work comes to an end */
    public BatchSize(int smallest) {
        this.smallest = smallest;
    }

    public int within(long nanosLeft) {
        if (nanosEach <= 0 || nanosLeft <= 0) {
            return smallest;
        }
        return (int) Math.clamp((long) (nanosLeft / nanosEach), smallest, Integer.MAX_VALUE);
    }

    /** What the last call cost. */
    public void took(int count, long nanos) {
        if (count <= 0) {
            return;
        }
        double last = (double) nanos / count;
        nanosEach = nanosEach < 0 ? last : WEIGHT_OF_LAST * last + (1 - WEIGHT_OF_LAST) * nanosEach;
    }
}
