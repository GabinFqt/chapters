package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.compat.jei.ChaptersJeiModPlugin;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.gabinx.chapters.e2e.client.HarnessSteps.add;
import static com.gabinx.chapters.e2e.client.HarnessSteps.command;
import static com.gabinx.chapters.e2e.client.HarnessSteps.id;
import static com.gabinx.chapters.e2e.client.HarnessSteps.until;

/** Times JEI with the big pack of the perf runs. Writes {@code perf-client.tsv}. */
final class PerfScript {
    private static final List<String> PERF = new ArrayList<>();
    private static long bootStartNs;
    private static long perfMarkNs;
    private static long lastFrameNs;
    private static long maxFrameNs;
    private static boolean timingFrames;

    private PerfScript() {
    }

    static boolean wanted() {
        return Boolean.getBoolean("chapters.e2e.perf");
    }

    /** On every tick while the player is in the new world and the locks are not applied yet. */
    static void playerJoined() {
        if (bootStartNs == 0) {
            bootStartNs = System.nanoTime();
        }
    }

    static void locksApplied() {
        perfMarkNs = System.nanoTime();
    }

    static void onTick() {
        if (timingFrames) {
            long now = System.nanoTime();
            if (lastFrameNs != 0) {
                maxFrameNs = Math.max(maxFrameNs, now - lastFrameNs);
            }
            lastFrameNs = now;
        }
    }

    static void write(Minecraft minecraft) throws IOException {
        Files.writeString(minecraft.gameDirectory.toPath().resolve("perf-client.tsv"), String.join("\n", PERF) + "\n");
    }

    static void build() {
        Item bulk = BuiltInRegistries.ITEM.getValue(id("chapters_e2e", "perf_0"));
        perf("boot_locks_ms", (System.nanoTime() - bootStartNs) / 1_000_000.0);
        startFrames();
        command("chapters add @s chapters:e2e_perf_bulk");
        until("perf-add", () -> JeiProbes.itemVisible(bulk), 2400, "bulk stage should reveal a perf item");
        add(minecraft -> {
            perf("add_visible_ms", (System.nanoTime() - perfMarkNs) / 1_000_000.0);
            perf("add_refresh_ms", refreshNumber(LogTap.sinceMark()));
            perf("add_max_frame_ms", maxFrameNs / 1_000_000.0);
            return true;
        });
        startFrames();
        command("chapters remove @s chapters:e2e_perf_bulk");
        until("perf-remove", () -> !JeiProbes.itemVisible(bulk), 2400, "bulk stage should hide the perf item");
        add(minecraft -> {
            perf("remove_visible_ms", (System.nanoTime() - perfMarkNs) / 1_000_000.0);
            perf("remove_refresh_ms", refreshNumber(LogTap.sinceMark()));
            perf("remove_max_frame_ms", maxFrameNs / 1_000_000.0);
            return true;
        });
        until("perf-remove-recipes", () -> !ChaptersJeiModPlugin.hasPendingOutputs(), 2400,
                "recipes of the bulk items should be hidden");
        add(minecraft -> {
            perf("remove_recipes_ms", (System.nanoTime() - perfMarkNs) / 1_000_000.0);
            perf("remove_recipes_max_frame_ms", maxFrameNs / 1_000_000.0);
            return true;
        });
        startFrames();
        WorldTrips.reloadAndWait("perf-reload");
        add(minecraft -> {
            perf("reload_ms", (System.nanoTime() - perfMarkNs) / 1_000_000.0);
            perf("reload_max_frame_ms", maxFrameNs / 1_000_000.0);
            return true;
        });
        startFrames();
        WorldTrips.respawn("perf-respawn");
        add(minecraft -> {
            perf("respawn_ms", (System.nanoTime() - perfMarkNs) / 1_000_000.0);
            perf("respawn_max_frame_ms", maxFrameNs / 1_000_000.0);
            return true;
        });
    }

    private static void startFrames() {
        add(minecraft -> {
            perfMarkNs = System.nanoTime();
            LogTap.mark();
            lastFrameNs = 0;
            maxFrameNs = 0;
            timingFrames = true;
            return true;
        });
    }

    private static void perf(String name, double value) {
        PERF.add(name + "\t" + String.format(Locale.ROOT, "%.3f", value));
    }

    private static double refreshNumber(List<String> lines) {
        String ms = ViewerLog.refreshMillis(lines);
        return ms == null ? -1 : Double.parseDouble(ms);
    }
}
