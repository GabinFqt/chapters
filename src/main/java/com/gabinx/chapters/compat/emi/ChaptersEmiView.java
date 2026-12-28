package com.gabinx.chapters.compat.emi;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.compat.ViewerWork;
import com.gabinx.chapters.compat.mekanism.MekanismChemicalIndex;
import com.gabinx.chapters.logic.ClientStageView;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

/**
 * Hides locked content in EMI without an EMI reload.
 * <p>
 * EMI always loads everything. The recipe manager is wrapped once per EMI load and filters each answer. The item list
 * is filtered again after a stage change: one hash lookup per listed stack. EMI rebuilds both on its own threads, so a
 * tick hook compares two references and puts the filter back when EMI replaced them.
 * <p>
 * When a later EMI lacks something that {@link EmiInternals} needs, or it fails at runtime, the predicates that
 * {@link ChaptersEmiPlugin} registers do the hiding, and each stage change costs one EMI reload.
 * <p>
 * Loaded only when EMI is installed.
 */
public final class ChaptersEmiView {
    private static volatile HiddenEmiContent hidden = HiddenEmiContent.NONE;
    private static volatile boolean fullReload = !canFilterInPlace();

    /** EMI's own list, kept so an unlock can bring stacks back. Client thread only, like the two below. */
    private static List<EmiStack> fullIndex = List.of();
    /** The list we gave EMI, and the content it was filtered for. */
    private static List<EmiStack> shownIndex;
    private static HiddenEmiContent shownFor;
    private static ViewerWork lastWork;

    private ChaptersEmiView() {
    }

    /** Checked once, when this class loads: at the first client tick, before EMI has loaded anything. */
    private static boolean canFilterInPlace() {
        List<String> missing = EmiInternals.missing();
        if (!missing.isEmpty()) {
            Chapters.LOGGER.warn(
                    "This EMI version has no {}. Chapters reloads EMI at each stage change instead of filtering it in place",
                    String.join(", ", missing));
        }
        return missing.isEmpty();
    }

    static HiddenEmiContent hidden() {
        return hidden;
    }

    /** True when EMI must be told what to hide through its plugin API. */
    static boolean fullReload() {
        return fullReload;
    }

    /** Called at most once per client tick, after the stages or the lock lists changed. */
    public static void onLockedContentChanged(ClientStageView.Hidden next) {
        if (hidden.sameIds(next)) {
            // Respawn sends everything again, and a stage may only lock travel.
            return;
        }
        hidden = new HiddenEmiContent(next, chemicalKeys());
        if (fullReload) {
            reload();
        } else {
            keepFiltered();
        }
    }

    /** The last time the item list was filtered, or {@code null}. For the client harness. */
    @Nullable
    public static ViewerWork lastWork() {
        return lastWork;
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        if (!fullReload) {
            keepFiltered();
        }
    }

    private static void keepFiltered() {
        try {
            EmiInternals.filterRecipes(ChaptersEmiView::hidden);
            filterIndex();
        } catch (LinkageError | RuntimeException e) {
            Chapters.LOGGER.warn("Could not filter EMI in place. Chapters now reloads EMI at each stage change", e);
            useFullReload();
        }
    }

    private static void filterIndex() {
        List<EmiStack> current = EmiInternals.index();
        HiddenEmiContent content = hidden;
        boolean rebuilt = current != shownIndex;
        if (!rebuilt && shownFor == content) {
            return;
        }
        // While EMI loads, its thread still changes the list. The next ticks come back here.
        if (!EmiInternals.loaded()) {
            return;
        }
        long started = System.nanoTime();
        List<EmiStack> full = rebuilt ? current : fullIndex;
        List<EmiStack> visible = content.visibleStacks(full);
        if (!EmiInternals.replaceIndex(current, visible)) {
            return;
        }
        fullIndex = full;
        shownIndex = visible;
        shownFor = content;
        if (visible == current) {
            return;
        }
        EmiInternals.bakeVisibleIndex();
        EmiInternals.refreshScreens();
        long took = System.nanoTime() - started;
        lastWork = new ViewerWork(took, took, took);
        Chapters.LOGGER.debug(
                "Recipe viewer refresh (EMI): {} of {} stacks visible, {} ms",
                visible.size(),
                full.size(),
                took / 1_000_000L
        );
    }

    /** From EMI's thread, at the start of each EMI load. */
    static void onEmiLoading() {
        if (fullReload) {
            return;
        }
        try {
            EmiInternals.filterWorkstations(ChaptersEmiView::hidden);
        } catch (LinkageError | RuntimeException e) {
            Chapters.LOGGER.warn("Could not filter EMI in place. Chapters now reloads EMI at each stage change", e);
            // This load has not reached the plugins' register step, so it already hides through the predicates.
            fullReload = true;
        }
    }

    /** Slower way that needs almost nothing from EMI's internals. Public so the client harness can check it. */
    public static void useFullReload() {
        fullReload = true;
        reload();
    }

    private static void reload() {
        if (Minecraft.getInstance().level == null) {
            // EMI loads by itself when the world is joined.
            return;
        }
        try {
            EmiInternals.reload();
        } catch (LinkageError | RuntimeException e) {
            Chapters.LOGGER.warn("Could not reload EMI. Locked content follows the stages at the next EMI reload", e);
        }
    }

    private static Predicate<Object> chemicalKeys() {
        return ModList.get().isLoaded("mekanism") ? MekanismChemicalIndex::isChemical : key -> false;
    }
}
