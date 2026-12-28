package com.gabinx.chapters.compat;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.compat.emi.ChaptersEmiView;
import com.gabinx.chapters.compat.jei.ChaptersJeiModPlugin;
import com.gabinx.chapters.compat.rei.ChaptersReiView;
import com.gabinx.chapters.logic.ClientRefreshCoalescer;
import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.stage.ClientStageIndices;
import com.gabinx.chapters.stage.RegistryContentCatalog;
import net.neoforged.fml.ModList;

public final class RecipeViewerCompat {
    private static final ClientRefreshCoalescer COALESCER = new ClientRefreshCoalescer(RecipeViewerCompat::applyNow);

    private RecipeViewerCompat() {
    }

    /** Mark the recipe viewer dirty; applied once at the end of the client tick. */
    public static void refresh() {
        COALESCER.schedule();
    }

    /** Apply any scheduled refresh. Called from the client tick hook. */
    public static void flushScheduled() {
        COALESCER.flush();
    }

    private static void applyNow() {
        boolean emi = ModList.get().isLoaded("emi");
        boolean jei = ModList.get().isLoaded("jei");
        boolean rei = ModList.get().isLoaded("roughlyenoughitems");
        if (!emi && !jei && !rei) {
            return;
        }
        ClientStageView.Hidden hidden = ClientStageIndices.hidden(RegistryContentCatalog.INSTANCE);
        if (rei) {
            // REI draws its own list next to that of another viewer, and reads nothing from it.
            ChaptersReiView.onLockedContentChanged(hidden);
        }
        if (emi) {
            // With both installed, EMI replaces JEI's screens and reads JEI's content: hiding it in JEI too would only
            // keep EMI from bringing it back.
            ChaptersEmiView.onLockedContentChanged(hidden);
            return;
        }
        if (!jei) {
            return;
        }
        long started = System.nanoTime();
        ChaptersJeiModPlugin.onLockedContentChanged(hidden);
        Chapters.LOGGER.debug(
                "Recipe viewer refresh: locked items: {}, locked fluids: {}, locked chemicals: {}, locked recipes: {}, {} ms",
                hidden.of(ContentKind.ITEM).size(),
                hidden.of(ContentKind.FLUID).size(),
                hidden.of(ContentKind.CHEMICAL).size(),
                hidden.of(ContentKind.RECIPE).size(),
                (System.nanoTime() - started) / 1_000_000L
        );
    }
}
