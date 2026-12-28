package com.gabinx.chapters.e2e.client;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads what JEI and the mod wrote to the log about ingredients that were added or removed. */
final class ViewerLog {
    private static final Pattern RUNTIME_COUNT = Pattern.compile("at runtime: (\\d+)");
    private static final Pattern REFRESH_MS = Pattern.compile("(\\d+) ms");

    private ViewerLog() {
    }

    static boolean noIngredientLines(List<String> lines) {
        return lines.stream().noneMatch(line -> line.contains("Ingredients are being"));
    }

    static boolean reloadLogOk(List<String> lines) {
        return countAdded(lines, "ItemStack") == 0
                && countAdded(lines, "FluidStack") == 0
                && countRemoved(lines, "ItemStack") <= 1
                && countRemoved(lines, "FluidStack") <= 1
                && lines.stream().noneMatch(line -> line.contains("at runtime: 1 "));
    }

    static long countAdded(List<String> lines, String type) {
        return lines.stream().filter(line -> line.contains("are being added") && line.contains(type)).count();
    }

    static long countRemoved(List<String> lines, String type) {
        return lines.stream().filter(line -> line.contains("are being removed") && line.contains(type)).count();
    }

    static int addedCount(List<String> lines, String type) {
        for (String line : lines) {
            if (line.contains("are being added") && line.contains(type)) {
                Matcher matcher = RUNTIME_COUNT.matcher(line);
                if (matcher.find()) {
                    return Integer.parseInt(matcher.group(1));
                }
            }
        }
        return -1;
    }

    static String refreshMillis(List<String> lines) {
        for (String line : lines) {
            if (line.contains("Recipe viewer refresh")) {
                Matcher matcher = REFRESH_MS.matcher(line);
                if (matcher.find()) {
                    return matcher.group(1);
                }
            }
        }
        return null;
    }
}
