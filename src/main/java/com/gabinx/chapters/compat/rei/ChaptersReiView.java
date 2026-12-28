package com.gabinx.chapters.compat.rei;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.compat.RecipeViewerCompat;
import com.gabinx.chapters.compat.ViewerWork;
import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.EntryHider;
import me.shedaniel.rei.api.client.REIRuntime;
import me.shedaniel.rei.api.client.overlay.ScreenOverlay;
import me.shedaniel.rei.api.client.registry.entry.EntryRegistry;
import me.shedaniel.rei.api.common.entry.EntryStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

/**
 * Hides locked content in REI with its public API and without a REI reload. {@link LockedRecipes} answers for the recipes.
 * The items and fluids are taken out of REI's entry list, and put back when their stage comes.
 * <p>
 * REI also has filtering rules for its list. They are not used here because REI remembers which recipes they hide: every
 * unlock would need {@link EntryRegistry#refilter()}, which reads each ingredient of each recipe again.
 * <p>
 * REI rebuilds its list on its own thread. The methods below take turns, so that never happens during a change made here.
 * <p>
 * Loaded only when REI is installed.
 */
public final class ChaptersReiView {
    private static volatile HiddenReiContent hidden = HiddenReiContent.NONE;

    /** From REI's first word about a reload to its last one. Its lists are not ours to change then. */
    private static boolean loading = true;
    /** Holds what was taken out of the list that REI has now. */
    private static EntryHider<EntryStack<?>> entries = new EntryHider<>(new ReiList());
    /** What that list was last changed for, or {@code null}. */
    @Nullable
    private static HiddenReiContent shownFor;
    @Nullable
    private static ViewerWork lastWork;

    private ChaptersReiView() {
    }

    static HiddenReiContent hidden() {
        return hidden;
    }

    /** @param newList whether REI is about to make its entry list again, with everything in it */
    static synchronized void onReiLoading(boolean newList) {
        loading = true;
        if (newList) {
            entries = new EntryHider<>(new ReiList());
            shownFor = null;
        }
    }

    static synchronized void onReiLoaded() {
        loading = false;
        // The stages and the locks may have come before REI was ready.
        RecipeViewerCompat.refresh();
    }

    /** Called at most once per client tick, after the stages or the lock lists changed, or after REI has loaded. */
    public static synchronized void onLockedContentChanged(ClientStageView.Hidden next) {
        if (!hidden.ids().equals(next)) {
            hidden = new HiddenReiContent(next);
        }
        if (loading || shownFor == hidden) {
            return;
        }
        shownFor = hidden;
        long started = System.nanoTime();
        try {
            if (entries.apply(hidden::hides)) {
                REIRuntime.getInstance().getOverlay().ifPresent(ScreenOverlay::queueReloadSearch);
            }
        } catch (LinkageError | RuntimeException e) {
            Chapters.LOGGER.warn("Could not change the item list of REI. It may show locked content", e);
            return;
        }
        long took = System.nanoTime() - started;
        lastWork = new ViewerWork(took, took, took);
        Chapters.LOGGER.debug("Recipe viewer refresh (REI): {} ms", took / 1_000_000L);
    }

    /** True while REI's list matches the locks. For the client harness. */
    public static synchronized boolean isSettled() {
        return !loading && shownFor == hidden;
    }

    /** The last time the list was changed, or {@code null}. For the client harness. */
    @Nullable
    public static synchronized ViewerWork lastWork() {
        return lastWork;
    }

    private static final class ReiList implements EntryHider.Shown<EntryStack<?>> {
        @Override
        public List<EntryStack<?>> entries() {
            return EntryRegistry.getInstance().getEntryStacks().toList();
        }

        @Override
        public void remove(Set<EntryStack<?>> entries) {
            EntryRegistry.getInstance().removeEntryIf(entries::contains);
        }

        @Override
        public void append(List<EntryStack<?>> entries) {
            EntryRegistry.getInstance().addEntries(entries);
        }
    }
}
