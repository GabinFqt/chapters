package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.perf.Measure;
import net.minecraft.server.MinecraftServer;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The numbers of one server benchmark and their limits. {@code wiki/Performance.md} says how a limit is chosen. The end
 * of a name tells the unit: {@code _ms}, {@code _us} and {@code _ns} are times.
 */
final class PerfRows {
    private final Map<String, Double> limits;
    private final Map<String, Measure> measured = new LinkedHashMap<>();

    PerfRows(Map<String, Double> limits) {
        this.limits = limits;
    }

    void add(String name, double value) {
        String unit = name.substring(name.lastIndexOf('_') + 1);
        boolean time = unit.equals("ms") || unit.equals("us") || unit.equals("ns");
        Double limit = limits.get(name);
        measured.put(name, limit == null ? Measure.shown(name, value, unit)
                : time ? Measure.time(name, value, unit, limit) : Measure.exact(name, value, unit, limit));
    }

    /** Before the limits are looked at: the numbers matter most when one of them is too high. */
    void write(MinecraftServer server, String file) {
        try {
            Files.write(server.getServerDirectory().resolve(file), measured.values().stream().map(Measure::line).toList());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Empty when every number is there and no size is above its limit. A time does not fail the test: whoever started this
     * server reads the file, and starts a second one to confirm a time that is too high ({@code scripts/measures.py}).
     */
    String failure() {
        List<String> wrong = new ArrayList<>();
        for (String name : limits.keySet()) {
            Measure measure = measured.get(name);
            if (measure == null) {
                wrong.add(name + " was not measured");
            } else if (!measure.isTime() && measure.fails()) {
                wrong.add(measure.toString());
            }
        }
        return String.join(", ", wrong);
    }
}
