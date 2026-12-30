package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.compat.ViewerWork;
import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.perf.MachineSpeed;
import com.gabinx.chapters.perf.Measure;
import com.gabinx.chapters.stage.ClientStageIndices;
import com.gabinx.chapters.stage.RegistryContentCatalog;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static com.gabinx.chapters.e2e.client.HarnessSteps.check;
import static com.gabinx.chapters.e2e.client.HarnessSteps.command;
import static com.gabinx.chapters.e2e.client.HarnessSteps.id;
import static com.gabinx.chapters.e2e.client.HarnessSteps.step;
import static com.gabinx.chapters.e2e.client.HarnessSteps.until;
import static com.gabinx.chapters.e2e.client.WorldTrips.rejoin;

/**
 * How long the recipe viewer takes to follow the locks of a pack that locks 20 000 items and more: every item and fluid
 * of the game and of the mods in the run. The times are {@code timing.large} rows, and lines of {@code perf-large.tsv} with
 * their limits: 2.5 times the slowest of three runs, and more on a slower machine. {@code scripts/measures.py} reads them,
 * and {@code wiki/Performance.md} explains it.
 */
final class LargePackScript {
    private static final int TIMEOUT_TICKS = 6000;
    private static final String JEI_CHECKS = "JEI was asked about each locked item";

    /**
     * What the rows need from the one recipe viewer of the run. The others may not be installed.
     *
     * @param crafting      whether a crafting recipe with this output shows. Its result is read from the recipe
     * @param smithing      the same for a smithing recipe. JEI has to build its layout to know the result
     * @param oneCall       the limit of every row for a viewer that does it all in one call whatever changed; {@code null}
     *                      for JEI, which has its own for each row
     */
    private record Viewer(String name, Predicate<Item> visible, BooleanSupplier settled, Supplier<ViewerWork> lastWork,
            BiPredicate<ResourceLocation, Item> crafting, BiPredicate<ResourceLocation, Item> smithing, @Nullable Limit oneCall) {
        boolean isJei() {
            return oneCall == null;
        }
    }

    /**
     * In milliseconds, on the machine of {@link MachineSpeed}.
     *
     * @param work    of the render thread
     * @param longest of it in one go: the freeze that a player could feel
     * @param total   until everything shows
     */
    private record Limit(int work, int longest, int total) {
    }

    private static final List<String> MEASURES = new ArrayList<>();

    /** The last work of the viewer before the change that is being timed. */
    private static ViewerWork before;

    private LargePackScript() {
    }

    //? if <26 {
    private static Viewer emi() {
        return new Viewer("emi", EmiProbes::itemVisible, EmiProbes::ready, () -> LogTap.lastWork("EMI matches the locks"),
                EmiProbes::recipeVisible, EmiProbes::recipeVisible, new Limit(40, 40, 40));
    }

    //?}
    private static Viewer rei() {
        return new Viewer("rei", ReiProbes::itemVisible, ReiProbes::ready, () -> LogTap.lastWork("REI matches the locks"),
                ReiProbes::recipeVisible, ReiProbes::recipeVisible, new Limit(120, 120, 120));
    }

    private static Viewer jei() {
        return new Viewer("jei", JeiProbes::itemVisible, () -> !ModInternals.jeiBusy(),
                () -> LogTap.lastWork("JEI matches the locks"), JeiProbes::craftingRecipeVisible, JeiProbes::smithingRecipeVisible, null);
    }

    //? if <26 {
    static void build(boolean emi, boolean rei) {
        Viewer viewer = emi ? emi() : rei ? rei() : jei();
    //?} else {
    /*static void build(boolean rei) {
        Viewer viewer = rei ? rei() : jei();
    *///?}
        String prefix = "timing.large." + viewer.name;
        Item one = item("perf_0");
        Item other = item("perf_1");

        until(prefix + ".ready", () -> viewer.settled.getAsBoolean() && viewer.lastWork.get() != null, TIMEOUT_TICKS,
                "the viewer should follow the locks after the first login");
        step(() -> content(prefix));
        step(() -> ViewerTiming.report(prefix + ".machine", String.format(Locale.ROOT,
                "The limits are multiplied by %.2f, the speed of this machine", MachineSpeed.factor())));
        limits(viewer, prefix + ".first-login", new Limit(1_300, 110, 4_300));
        if (viewer.isJei()) {
            jeiChecks(prefix + ".first-login-checks", new Limit(300, 45, 3_800));
        }
        check(prefix + ".hidden", () -> !viewer.visible.test(one) && !viewer.visible.test(other),
                "locked items should be hidden");
        check(prefix + ".recipes-hidden", () -> recipesHidden(viewer, one, other), "recipes of locked items should be hidden");

        change(viewer, prefix + ".one-unlock", "chapters add @s chapters:e2e_large_one",
                () -> viewer.visible.test(one), new Limit(20, 20, 20));
        check(prefix + ".one-shown", () -> !viewer.visible.test(other), "the other items should stay hidden");
        change(viewer, prefix + ".one-relock", "chapters remove @s chapters:e2e_large_one",
                () -> !viewer.visible.test(one), new Limit(62, 62, 62));

        change(viewer, prefix + ".all-unlock", "chapters add @s chapters:e2e_large",
                () -> viewer.visible.test(one) && viewer.visible.test(other), new Limit(410, 40, 1_900));
        check(prefix + ".recipes-shown", () -> recipesShown(viewer, one, other), "recipes of unlocked items should be back");
        change(viewer, prefix + ".all-relock", "chapters remove @s chapters:e2e_large",
                () -> !viewer.visible.test(one) && !viewer.visible.test(other), new Limit(450, 48, 2_000));

        step(() -> before = viewer.lastWork.get());
        rejoin(prefix + ".rejoin");
        until(prefix + ".second-login-done", () -> viewer.settled.getAsBoolean() && viewer.lastWork.get() != null
                && viewer.lastWork.get() != before && !viewer.visible.test(one), TIMEOUT_TICKS,
                "the viewer should follow the locks after the second login");
        limits(viewer, prefix + ".second-login", new Limit(520, 67, 1_200));
        if (viewer.isJei()) {
            jeiChecks(prefix + ".second-login-checks", new Limit(80, 45, 880));
        }
        check(prefix + ".recipes-hidden-again", () -> recipesHidden(viewer, one, other),
                "recipes of locked items should be hidden after the second login");
        step(LargePackScript::write);
    }

    private static void change(Viewer viewer, String id, String command, BooleanSupplier done, Limit jei) {
        step(() -> before = viewer.lastWork.get());
        command(command);
        until(id + "-done", () -> done.getAsBoolean() && viewer.settled.getAsBoolean() && viewer.lastWork.get() != before,
                TIMEOUT_TICKS, "the viewer should follow the change");
        limits(viewer, id, jei);
    }

    private static void limits(Viewer viewer, String id, Limit jei) {
        step(() -> limits(viewer.lastWork.get(), id, viewer.isJei() ? jei : viewer.oneCall));
    }

    /** The recipes that no JEI category lists, searched item by item after the pass. */
    private static void jeiChecks(String id, Limit limit) {
        until(id + "-done", () -> !ModInternals.jeiChecking() && LogTap.lastWork(JEI_CHECKS) != null,
                TIMEOUT_TICKS, "JEI should have been asked about every locked item");
        step(() -> {
            ViewerWork work = LogTap.lastWork(JEI_CHECKS);
            if (work != null) {
                limits(work, id, limit);
            }
        });
    }

    private static void limits(ViewerWork work, String id, Limit limit) {
        Measure spent = Measure.time(id + ".work", work.workNanos() / 1e6, "ms", limit.work);
        Measure longest = Measure.time(id + ".longest", work.longestNanos() / 1e6, "ms", limit.longest);
        Measure total = Measure.time(id + ".total", work.totalNanos() / 1e6, "ms", limit.total);
        ViewerTiming.report(id, String.format(Locale.ROOT,
                "%.1f ms of work (limit %.0f), at most %.1f ms in one go (limit %.0f), %.1f ms in all (limit %.0f)",
                spent.value(), spent.limit(), longest.value(), longest.limit(), total.value(), total.limit()));
        for (Measure measure : List.of(spent, longest, total)) {
            MEASURES.add(measure.line());
        }
    }

    private static void write() {
        try {
            Files.write(Minecraft.getInstance().gameDirectory.toPath().resolve("perf-large.tsv"), MEASURES);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** How large the pack is: read here, so that the wiki does not have to guess. */
    private static void content(String prefix) {
        ClientStageView.Hidden hidden = ClientStageIndices.hidden(RegistryContentCatalog.INSTANCE);
        //? if <26 {
        ViewerTiming.report(prefix + ".content", String.format(Locale.ROOT,
                "%d of %d items, %d of %d fluids and %d recipe ids locked, %d recipes in the game",
                hidden.of(ContentKind.ITEM).size(), BuiltInRegistries.ITEM.size(),
                hidden.of(ContentKind.FLUID).size(), BuiltInRegistries.FLUID.size(),
                hidden.of(ContentKind.RECIPE).size(),
                Minecraft.getInstance().level.getRecipeManager().getRecipes().size()));
        //?} else {
        /*ViewerTiming.report(prefix + ".content", String.format(Locale.ROOT,
                "%d of %d items, %d of %d fluids and %d recipe ids locked",
                hidden.of(ContentKind.ITEM).size(), BuiltInRegistries.ITEM.size(),
                hidden.of(ContentKind.FLUID).size(), BuiltInRegistries.FLUID.size(),
                hidden.of(ContentKind.RECIPE).size()));
        *///?}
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
