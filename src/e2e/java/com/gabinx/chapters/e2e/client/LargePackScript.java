package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.compat.ViewerWork;
import com.gabinx.chapters.compat.emi.ChaptersEmiView;
import com.gabinx.chapters.compat.jei.ChaptersJeiModPlugin;
import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.stage.ClientStageIndices;
import com.gabinx.chapters.stage.RegistryContentCatalog;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static com.gabinx.chapters.e2e.client.HarnessSteps.check;
import static com.gabinx.chapters.e2e.client.HarnessSteps.command;
import static com.gabinx.chapters.e2e.client.HarnessSteps.id;
import static com.gabinx.chapters.e2e.client.HarnessSteps.row;
import static com.gabinx.chapters.e2e.client.HarnessSteps.step;
import static com.gabinx.chapters.e2e.client.HarnessSteps.until;
import static com.gabinx.chapters.e2e.client.WorldTrips.rejoin;

/**
 * How long the recipe viewer takes to follow the locks of a pack that locks 20 000 items and more: every item and fluid
 * of the game and of the mods in the run. The times are {@code timing.large} rows. Each has a limit that fails the run,
 * several times what a CI machine without a graphics card should need: it catches work that grows with items × recipes,
 * not one that doubles.
 */
final class LargePackScript {
    private static final int TIMEOUT_TICKS = 6000;

    /** What the rows need from JEI or from EMI. The other one may not be installed. */
    private record Viewer(String name, Predicate<Item> visible, BooleanSupplier settled, Supplier<ViewerWork> lastWork) {
    }

    /** EMI does it all in one call, whatever changed. */
    private static final int EMI_LIMIT = 150;

    /** The last work of the viewer before the change that is being timed. */
    private static ViewerWork before;

    private LargePackScript() {
    }

    static void build(boolean emi) {
        Viewer viewer = emi
                ? new Viewer("emi", EmiProbes::itemVisible, EmiProbes::ready, ChaptersEmiView::lastWork)
                : new Viewer("jei", JeiProbes::itemVisible, () -> !ChaptersJeiModPlugin.hasPendingOutputs(),
                        ChaptersJeiModPlugin::lastWork);
        String prefix = "timing.large." + viewer.name;
        Item one = item("perf_0");
        Item other = item("perf_1");

        until(prefix + ".ready", () -> viewer.settled.getAsBoolean() && viewer.lastWork.get() != null, TIMEOUT_TICKS,
                "the viewer should follow the locks after the first login");
        step(() -> content(prefix));
        limits(viewer, prefix + ".first-login", 5_000, 12_000);
        if (!emi) {
            jeiChecks(prefix + ".first-login-checks", 800, 8_000);
        }
        check(prefix + ".hidden", () -> !viewer.visible.test(one) && !viewer.visible.test(other),
                "locked items should be hidden");
        check(prefix + ".recipes-hidden", () -> recipesHidden(emi, one, other), "recipes of locked items should be hidden");

        change(viewer, prefix + ".one-unlock", "chapters add @s chapters:e2e_large_one",
                () -> viewer.visible.test(one), 100, 100);
        check(prefix + ".one-shown", () -> !viewer.visible.test(other), "the other items should stay hidden");
        change(viewer, prefix + ".one-relock", "chapters remove @s chapters:e2e_large_one",
                () -> !viewer.visible.test(one), 100, 100);

        change(viewer, prefix + ".all-unlock", "chapters add @s chapters:e2e_large",
                () -> viewer.visible.test(one) && viewer.visible.test(other), 1_000, 5_000);
        check(prefix + ".recipes-shown", () -> recipesShown(emi, one, other), "recipes of unlocked items should be back");
        change(viewer, prefix + ".all-relock", "chapters remove @s chapters:e2e_large",
                () -> !viewer.visible.test(one) && !viewer.visible.test(other), 1_600, 2_000);

        step(() -> before = viewer.lastWork.get());
        rejoin(prefix + ".rejoin");
        until(prefix + ".second-login-done", () -> viewer.settled.getAsBoolean() && viewer.lastWork.get() != null
                && viewer.lastWork.get() != before && !viewer.visible.test(one), TIMEOUT_TICKS,
                "the viewer should follow the locks after the second login");
        limits(viewer, prefix + ".second-login", 4_000, 6_500);
        if (!emi) {
            jeiChecks(prefix + ".second-login-checks", 250, 2_600);
        }
        check(prefix + ".recipes-hidden-again", () -> recipesHidden(emi, one, other),
                "recipes of locked items should be hidden after the second login");
    }

    private static void change(Viewer viewer, String id, String command, BooleanSupplier done, int workLimit, int totalLimit) {
        step(() -> before = viewer.lastWork.get());
        command(command);
        until(id + "-done", () -> done.getAsBoolean() && viewer.settled.getAsBoolean() && viewer.lastWork.get() != before,
                TIMEOUT_TICKS, "the viewer should follow the change");
        limits(viewer, id, workLimit, totalLimit);
    }

    /** Both times must stay under their limit, in milliseconds. The two given are for JEI. */
    private static void limits(Viewer viewer, String id, int workLimit, int totalLimit) {
        boolean emi = viewer.name.equals("emi");
        step(() -> limits(viewer.lastWork.get(), id, emi ? EMI_LIMIT : workLimit, emi ? EMI_LIMIT : totalLimit));
    }

    /** The recipes that no JEI category lists, searched item by item after the pass. */
    private static void jeiChecks(String id, int workLimit, int totalLimit) {
        until(id + "-done", () -> !ChaptersJeiModPlugin.hasPendingChecks() && ChaptersJeiModPlugin.lastCheck() != null,
                TIMEOUT_TICKS, "JEI should have been asked about every locked item");
        step(() -> {
            ViewerWork work = ChaptersJeiModPlugin.lastCheck();
            if (work != null) {
                limits(work, id, workLimit, totalLimit);
            }
        });
    }

    private static void limits(ViewerWork work, String id, int workLimit, int totalLimit) {
        double workMillis = work.workNanos() / 1e6;
        double totalMillis = work.totalNanos() / 1e6;
        ViewerTiming.report(id, String.format(Locale.ROOT,
                "%.1f ms of work (limit %d), at most %.1f ms in one go, %.1f ms in all (limit %d)",
                workMillis, workLimit, work.longestNanos() / 1e6, totalMillis, totalLimit));
        row(id + ".limit", workMillis <= workLimit && totalMillis <= totalLimit,
                workMillis <= workLimit && totalMillis <= totalLimit ? "" : "slower than the limit");
    }

    /** How large the pack is: read here, so that the wiki does not have to guess. */
    private static void content(String prefix) {
        ClientStageView.Hidden hidden = ClientStageIndices.hidden(RegistryContentCatalog.INSTANCE);
        ViewerTiming.report(prefix + ".content", String.format(Locale.ROOT,
                "%d of %d items, %d of %d fluids and %d recipe ids locked, %d recipes in the game",
                hidden.of(ContentKind.ITEM).size(), BuiltInRegistries.ITEM.size(),
                hidden.of(ContentKind.FLUID).size(), BuiltInRegistries.FLUID.size(),
                hidden.of(ContentKind.RECIPE).size(),
                Minecraft.getInstance().level.getRecipeManager().getRecipes().size()));
    }

    private static boolean recipesHidden(boolean emi, Item crafted, Item smithed) {
        return !craftVisible(emi, crafted) && !smithVisible(emi, smithed);
    }

    private static boolean recipesShown(boolean emi, Item crafted, Item smithed) {
        return craftVisible(emi, crafted) && smithVisible(emi, smithed);
    }

    /** Its result is read from the recipe. */
    private static boolean craftVisible(boolean emi, Item crafted) {
        var recipe = id("chapters_e2e", "large_craft_0");
        return emi ? EmiProbes.recipeVisible(recipe, crafted) : JeiProbes.craftingRecipeVisible(recipe, crafted);
    }

    /** JEI has to build its layout to know the result. */
    private static boolean smithVisible(boolean emi, Item smithed) {
        var recipe = id("chapters_e2e", "large_smith_1");
        return emi ? EmiProbes.recipeVisible(recipe, smithed) : JeiProbes.smithingRecipeVisible(recipe, smithed);
    }

    private static Item item(String path) {
        return BuiltInRegistries.ITEM.get(id("chapters_e2e", path));
    }
}
