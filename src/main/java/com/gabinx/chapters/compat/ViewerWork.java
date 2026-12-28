package com.gabinx.chapters.compat;

/**
 * The time a recipe viewer took to follow a change of the locks.
 *
 * @param workNanos    render thread time
 * @param longestNanos the most render thread time in one go, which is what a player could feel
 * @param totalNanos   from the change until the viewer fully showed it, the ticks in between included
 */
public record ViewerWork(long workNanos, long longestNanos, long totalNanos) {
    public static final class Clock {
        private final long started = System.nanoTime();
        private long work;
        private long longest;

        public void time(Runnable part) {
            long before = System.nanoTime();
            part.run();
            long took = System.nanoTime() - before;
            work += took;
            longest = Math.max(longest, took);
        }

        public ViewerWork stop() {
            return new ViewerWork(work, longest, System.nanoTime() - started);
        }
    }
}
