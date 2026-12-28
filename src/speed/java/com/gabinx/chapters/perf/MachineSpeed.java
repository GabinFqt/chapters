package com.gabinx.chapters.perf;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * How much slower this machine is than the one the time limits were measured on, so that one limit is tight on a fast
 * computer and still fair on a busy CI machine. It times work like that of Chapters, but that Chapters cannot slow down:
 * building a table of ids, looking all of them up, and sorting them.
 */
public final class MachineSpeed {
    private static final int IDS = 20_000;
    private static final int RUNS = 25;
    /** The best of three medians of that work on an Apple M1 Max with Java 21, in milliseconds. */
    private static final double REFERENCE_MILLIS = 2.4;

    private static double factor;
    private static volatile Object sink;

    private MachineSpeed() {
    }

    /** 1 on the machine of the limits and on any faster one. Measured at the first call, in about 0.3 s. */
    public static synchronized double factor() {
        if (factor == 0) {
            factor = Math.max(1, millis() / REFERENCE_MILLIS);
        }
        return factor;
    }

    static double millis() {
        String[] ids = new String[IDS];
        for (int i = 0; i < IDS; i++) {
            ids[i] = "mod" + i % 100 + ":item_" + i * 7919 % IDS;
        }
        for (int run = 0; run < RUNS; run++) {
            work(ids);
        }
        double best = Double.MAX_VALUE;
        long[] nanos = new long[RUNS];
        for (int attempt = 0; attempt < 3; attempt++) {
            for (int run = 0; run < RUNS; run++) {
                long start = System.nanoTime();
                work(ids);
                nanos[run] = System.nanoTime() - start;
            }
            Arrays.sort(nanos);
            best = Math.min(best, nanos[RUNS / 2] / 1e6);
        }
        return best;
    }

    private static void work(String[] ids) {
        Map<String, Integer> table = new HashMap<>();
        for (int i = 0; i < ids.length; i++) {
            table.put(ids[i], i);
        }
        int found = 0;
        for (String id : ids) {
            found += table.get(id);
        }
        String[] sorted = ids.clone();
        Arrays.sort(sorted);
        sink = sorted[found & 1];
    }
}
