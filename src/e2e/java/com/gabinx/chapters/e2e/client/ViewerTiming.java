package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.compat.RecipeViewerCompat;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.ClientStageCache;
import com.gabinx.chapters.stage.ClientStageIndices;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

import static com.gabinx.chapters.e2e.client.E2eClientHarness.check;
import static com.gabinx.chapters.e2e.client.E2eClientHarness.row;
import static com.gabinx.chapters.e2e.client.E2eClientHarness.step;
import static com.gabinx.chapters.e2e.client.E2eClientHarness.until;

/**
 * How long the recipe viewer takes to hide and show every vanilla item, which one client-side stage locks for the
 * occasion. The times are rows of the report and lines of the log. None of them can fail the run: {@link LargePackScript}
 * has the limits. The rows about what is visible can.
 */
final class ViewerTiming {
    private static final ResourceLocation STAGE = E2eClientHarness.id("chapters_e2e", "timing");

    private static Set<ResourceLocation> stagesBefore = Set.of();
    private static long hideStarted;
    private static double hideCall;
    private static long revealStarted;
    private static double revealCall;

    private ViewerTiming() {
    }

    /**
     * @param settled true once the viewer has nothing left to hide
     * @param locked  an item that the player's real stages keep hidden
     */
    static void build(String viewer, Predicate<Item> visible, BooleanSupplier settled, Item locked) {
        Map<ResourceLocation, Set<ResourceLocation>> items = new HashMap<>();
        for (ResourceLocation id : BuiltInRegistries.ITEM.keySet()) {
            if (id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) && BuiltInRegistries.ITEM.get(id) != Items.AIR) {
                items.put(id, Set.of(STAGE));
            }
        }
        String prefix = "timing." + viewer;

        step(() -> {
            stagesBefore = ClientStageCache.snapshot();
            ClientStageCache.add(STAGE);
            ClientStageIndices.replace(new LockIndex.Builder()
                    .put(ContentKind.ITEM, items)
                    .put(ContentKind.ITEM, Restriction.JEI, items)
                    .build());
            refreshMillis();
        });
        until(prefix + ".ready", settled, "the viewer should be done with the locks of the timing");
        check(prefix + ".all-shown", () -> visible.test(Items.STONE) && visible.test(locked), "every item should be visible");

        step(() -> {
            ClientStageCache.remove(STAGE);
            hideStarted = System.nanoTime();
            hideCall = refreshMillis();
        });
        until(prefix + ".hidden", settled, "the viewer should finish hiding");
        step(() -> report(prefix + ".hide", String.format(Locale.ROOT,
                "%d items: %.1f ms in the call, %.1f ms until their recipes are gone",
                items.size(), hideCall, (System.nanoTime() - hideStarted) / 1_000_000.0)));
        check(prefix + ".all-hidden", () -> !visible.test(Items.STONE), "every item should be hidden");

        step(() -> {
            ClientStageCache.add(STAGE);
            revealStarted = System.nanoTime();
            revealCall = refreshMillis();
        });
        until(prefix + ".revealed", settled, "the viewer should finish showing");
        step(() -> report(prefix + ".reveal", String.format(Locale.ROOT,
                "%d items: %.1f ms in the call, %.1f ms until they and their recipes are back",
                items.size(), revealCall, (System.nanoTime() - revealStarted) / 1_000_000.0)));
        check(prefix + ".shown-again", () -> visible.test(Items.STONE), "every item should be visible again");

        step(() -> {
            ClientStageCache.set(stagesBefore);
            ClientStageIndices.replace(StageManager.get().book().index().forClients());
            refreshMillis();
        });
        until(prefix + ".restored", settled, "the viewer should be done with the real locks");
        check(prefix + ".real-locks", () -> visible.test(Items.STONE) && !visible.test(locked), "the real locks should be back");
    }

    /** Does now what the next client tick would do, on the same thread. */
    private static double refreshMillis() {
        RecipeViewerCompat.refresh();
        long started = System.nanoTime();
        RecipeViewerCompat.flushScheduled();
        return (System.nanoTime() - started) / 1_000_000.0;
    }

    static void report(String id, String text) {
        row(id, true, text);
        Chapters.LOGGER.info("{}: {}", id, text);
    }
}
