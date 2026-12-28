package com.gabinx.chapters.e2e.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/** What the scripts are made of: steps that run one after the other, at most one per client tick, and report rows. */
final class HarnessSteps {
    private static final List<Step> STEPS = new ArrayList<>();
    private static final List<String> ROWS = new ArrayList<>();
    private static int next;
    private static boolean failed;

    private HarnessSteps() {
    }

    /** @return {@code true} when the step is over */
    @FunctionalInterface
    interface Step {
        boolean tick(Minecraft minecraft);
    }

    static boolean allDone() {
        return next >= STEPS.size();
    }

    static void tick(Minecraft minecraft) {
        if (STEPS.get(next).tick(minecraft)) {
            next++;
        }
    }

    static List<String> rows() {
        return ROWS;
    }

    static boolean anyFailed() {
        return failed;
    }

    static void add(Step step) {
        STEPS.add(step);
    }

    static ResourceLocation id(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("minecraft", path);
    }

    static void command(String command) {
        STEPS.add(minecraft -> {
            if (!(minecraft.player instanceof LocalPlayer local)) {
                row("command", false, "no player for /" + command);
                return true;
            }
            local.connection.sendCommand(command);
            return true;
        });
    }

    static void step(Runnable action) {
        STEPS.add(minecraft -> {
            action.run();
            return true;
        });
    }

    static void until(String id, BooleanSupplier condition, String why) {
        until(id, condition, 3600, why);
    }

    static void until(String id, BooleanSupplier condition, int ticks, String why) {
        STEPS.add(new Until(id, condition, ticks, why));
    }

    static void settle() {
        pause(20);
    }

    static void pause(int ticks) {
        STEPS.add(new Wait(ticks));
    }

    static void mark() {
        STEPS.add(minecraft -> {
            LogTap.mark();
            return true;
        });
    }

    static void check(String id, BooleanSupplier ok, String why) {
        STEPS.add(minecraft -> {
            boolean pass;
            try {
                pass = ok.getAsBoolean();
            } catch (RuntimeException e) {
                row(id, false, e.toString());
                return true;
            }
            row(id, pass, pass ? "" : why);
            return true;
        });
    }

    static void expect(String id, Predicate<List<String>> test, String why) {
        STEPS.add(minecraft -> {
            List<String> lines = LogTap.sinceMark();
            boolean pass;
            try {
                pass = test.test(lines);
            } catch (RuntimeException e) {
                row(id, false, e.toString());
                return true;
            }
            row(id, pass, pass ? "" : why + " lines=" + lines);
            return true;
        });
    }

    static void row(String id, boolean pass, String detail) {
        if (!pass) {
            failed = true;
        }
        ROWS.add("| " + id + " | " + (pass ? "PASS" : "FAIL") + " | " + detail.replace("|", "/") + " |");
    }

    private static final class Wait implements Step {
        private int left;

        private Wait(int ticks) {
            this.left = ticks;
        }

        @Override
        public boolean tick(Minecraft minecraft) {
            return --left <= 0;
        }
    }

    private static final class Until implements Step {
        private final String id;
        private final BooleanSupplier condition;
        private int left;
        private final String why;

        private Until(String id, BooleanSupplier condition, int timeout, String why) {
            this.id = id;
            this.condition = condition;
            this.left = timeout;
            this.why = why;
        }

        @Override
        public boolean tick(Minecraft minecraft) {
            if (condition.getAsBoolean()) {
                row(id, true, "");
                return true;
            }
            if (--left <= 0) {
                String screen = minecraft.screen == null ? "no screen" : minecraft.screen.getClass().getSimpleName();
                row(id, false, why + " (" + screen + ")");
                return true;
            }
            return false;
        }
    }
}
