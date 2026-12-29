package com.gabinx.chapters.perf;

import java.util.Locale;

/**
 * One number of a benchmark and its limit. A size or a count is the same on every machine: above its limit, the run fails.
 * A time also depends on what else the machine does. Above its limit it is only reported, and it fails the run above twice
 * that, once a second measure confirms it. {@code wiki/Performance.md} explains the rule.
 *
 * @param limit      {@link Double#NaN} when the number is only shown
 * @param failsAbove {@link Double#NaN} in the same case
 */
public record Measure(String name, double value, String unit, double limit, double failsAbove) {
    /** How far above its limit a time still passes: more than any run of the workflow was by noise alone. */
    private static final double MARGIN = 2;

    /** @param limit on the machine of {@link MachineSpeed}. It grows on a slower one */
    public static Measure time(String name, double value, String unit, double limit) {
        double here = limit * MachineSpeed.factor();
        return new Measure(name, value, unit, here, MARGIN * here);
    }

    public static Measure exact(String name, double value, String unit, double limit) {
        return new Measure(name, value, unit, limit, limit);
    }

    public static Measure shown(String name, double value, String unit) {
        return new Measure(name, value, unit, Double.NaN, Double.NaN);
    }

    public boolean isTime() {
        return failsAbove > limit;
    }

    public boolean overLimit() {
        return value > limit;
    }

    public boolean fails() {
        return value > failsAbove;
    }

    /** The line that {@code scripts/measures.py} reads. */
    public String line() {
        return String.join("\t", name, number(value), unit, number(limit), number(failsAbove));
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%s: %.4g %s, limit %.4g, fails above %.4g", name, value, unit, limit, failsAbove);
    }

    private static String number(double value) {
        return Double.isNaN(value) ? "" : String.format(Locale.ROOT, "%.5f", value);
    }
}
