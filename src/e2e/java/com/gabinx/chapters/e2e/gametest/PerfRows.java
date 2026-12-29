package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.perf.MachineSpeed;
import net.minecraft.server.MinecraftServer;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The numbers of one server benchmark and their limits. {@code wiki/Performance.md} says how a limit is chosen. The end
 * of a name tells the unit: {@code _ms}, {@code _us} and {@code _ns} are times, whose limits follow the speed of the
 * machine.
 */
final class PerfRows {
    private final Map<String, Double> limits;
    private final Map<String, Double> measured = new LinkedHashMap<>();

    PerfRows(Map<String, Double> limits) {
        this.limits = limits;
    }

    void add(String name, double value) {
        measured.put(name, value);
    }

    double get(String name) {
        return measured.get(name);
    }

    /** Before the limits are looked at: the numbers matter most when one of them is too high. */
    void write(MinecraftServer server, String file) {
        StringBuilder text = new StringBuilder();
        measured.forEach((name, value) -> text.append(name).append('\t').append(format(value)).append('\t')
                .append(limits.containsKey(name) ? format(limit(name)) : "").append('\n'));
        try {
            Files.writeString(server.getServerDirectory().resolve(file), text);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Empty when every number is there and under its limit. */
    String tooSlow() {
        List<String> slow = new ArrayList<>();
        for (String name : limits.keySet()) {
            Double value = measured.get(name);
            if (value == null) {
                slow.add(name + " was not measured");
            } else if (value > limit(name)) {
                slow.add(name + " " + format(value) + " > " + format(limit(name)));
            }
        }
        return slow.isEmpty() ? "" : "over the limit: " + String.join(", ", slow);
    }

    private double limit(String name) {
        boolean time = name.endsWith("_ms") || name.endsWith("_us") || name.endsWith("_ns");
        return limits.get(name) * (time ? MachineSpeed.factor() : 1);
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }
}
