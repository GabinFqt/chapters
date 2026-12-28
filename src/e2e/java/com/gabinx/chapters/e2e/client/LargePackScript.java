package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.compat.ViewerWork;
import com.gabinx.chapters.compat.emi.ChaptersEmiView;
import com.gabinx.chapters.compat.jei.ChaptersJeiModPlugin;
import com.gabinx.chapters.compat.rei.ChaptersReiView;
import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.stage.ClientStageIndices;
import com.gabinx.chapters.stage.RegistryContentCatalog;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.Locale;
import java.util.function.BiPredicate;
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

    /**
     * What the rows need from the one recipe viewer of the run. The others may not be installed.
     *
     * @param crafting      whether a crafting recipe with this output shows. Its result is read from the recipe
     * @param smithing      the same for a smithing recipe. JEI has to build its layout to know the result
     * @param oneCallLimit  the limit of every row, in milliseconds, for a viewer that does it all in one call whatever
     *                      changed; 0 for JEI, which has its own for each row
     */
    private record Viewer(String name, Predicate<Item> visible, BooleanSupplier settled, Supplier<ViewerWork> lastWork,
            BiPredicate<ResourceLocation, Item> crafting, BiPredicate<ResourceLocation, Item> smithing, int oneCallLimit) {
        boolean isJei() {
            return oneCallLimit == 0;
        }
    }

    /** The last work of the viewer before the change that is being timed. */
    private static ViewerWork before;

    private LargePackScript() {
    }

    private static Viewer emi() {
        return new Viewer("emi", EmiProbes::itemVisible, EmiProbes::ready, ChaptersEmiView::lastWork,
                EmiProbes::recipeVisible, EmiProbes::recipeVisible, 250);
    }

    private static Viewer rei() {
        return new Viewer("rei", ReiProbes::itemVisible, ReiProbes::ready, ChaptersReiView::lastWork,
                ReiProbes::recipeVisible, ReiProbes::recipeVisible, 1_000);
    }

    private static Viewer jei() {
        return new Viewer("jei", JeiProbes::itemVisible, () -> !ChaptersJeiModPlugin.hasPendingOutputs(),
                ChaptersJeiModPlugin::lastWork, JeiProbes::craftingRecipeVisible, JeiProbes::smithingRecipeVisible, 0);
    }

    static void build(boolean emi, boolean rei) {
        Viewer viewer = emi ? emi() : rei ? rei() : jei();
        String prefix = "timing.large." + viewer.name;
        Item one = item("perf_0");
        Item other = item("perf_1");

        until(prefix + ".ready", () -> viewer.settled.getAsBoolean() && viewer.lastWork.get() != null, TIMEOUT_TICKS,
                "the viewer should follow the locks after the first login");
        step(() -> content(prefix));
        limits(viewer, prefix + ".first-login", 5_000, 12_000);
        if (viewer.isJei()) {
            jeiChecks(prefix + ".first-login-checks", 800, 8_000);
        }
        check(prefix + ".hidden", () -> !viewer.visible.test(one) && !viewer.visible.test(other),
                "locked items should be hidden");
        check(prefix + ".recipes-hidden", () -> recipesHidden(viewer, one, other), "recipes of locked items should be hidden");

        change(viewer, prefix + ".one-unlock", "chapters add @s chapters:e2e_large_one",
                () -> viewer.visible.test(one), 100, 100);
        check(prefix + ".one-shown", () -> !viewer.visible.test(other), "the other items should stay hidden");
        change(viewer, prefix + ".one-relock", "chapters remove @s chapters:e2e_large_one",
                () -> !viewer.visible.test(one), 100, 100);

        change(viewer, prefix + ".all-unlock", "chapters add @s chapters:e2e_large",
                () -> viewer.visible.test(one) && viewer.visible.test(other), 1_000, 5_000);
        check(prefix + ".recipes-shown", () -> recipesShown(viewer, one, other), "recipes of unlocked items should be back");
        change(viewer, prefix + ".all-relock", "chapters remove @s chapters:e2e_large",
                () -> !viewer.visible.test(one) && !viewer.visible.test(other), 1_600, 2_000);

        step(() -> before = viewer.lastWork.get());
        rejoin(prefix + ".rejoin");
        until(prefix + ".second-login-done", () -> viewer.settled.getAsBoolean() && viewer.lastWork.get() != null
                && viewer.lastWork.get() != before && !viewer.visible.test(one), TIMEOUT_TICKS,
                "the viewer should follow the locks after the second login");
        limits(viewer, prefix + ".second-login", 4_000, 6_500);
        if (viewer.isJei()) {
            jeiChecks(prefix + ".second-login-checks", 250, 2_600);
        }
        check(prefix + ".recipes-hidden-again", () -> recipesHidden(viewer, one, other),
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
        step(() -> limits(viewer.lastWork.get(), id, viewer.isJei() ? workLimit : viewer.oneCallLimit,
                viewer.isJei() ? totalLimit : viewer.oneCallLimit));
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

    private static boolean recipesHidden(Viewer viewer, Item crafted, Item smithed) {
        return !craftVisible(viewer, crafted) && !smithVisible(viewer, smithed);
    }

    private static boolean recipesShown(Viewer viewer, Item crafted, Item smithed) {
        return craftVisible(viewer, crafted) && smithVisible(viewer, smithed);
    }

    private static boolean craftVisible(Viewer viewer, Item crafted) {
        return viewer.crafting.test(id("chapters_e2e", "large_craft_0"), crafted);
    }

    private static boolean smithVisible(Viewer viewer, Item smithed) {
        return viewer.smithing.test(id("chapters_e2e", "large_smith_1"), smithed);
    }

    private static Item item(String path) {
        return BuiltInRegistries.ITEM.get(id("chapters_e2e", path));
    }
}
