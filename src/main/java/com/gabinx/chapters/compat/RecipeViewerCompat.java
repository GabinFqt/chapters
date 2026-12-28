package com.gabinx.chapters.compat;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.compat.emi.ChaptersEmiView;
import com.gabinx.chapters.compat.jei.ChaptersJeiPlugin;
import com.gabinx.chapters.logic.ClientRefreshCoalescer;
import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.RegistryContentCatalog;
import com.gabinx.chapters.stage.ClientStageIndices;
import net.neoforged.fml.ModList;

import java.util.LinkedHashSet;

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
        if (ModList.get().isLoaded("emi")) {
            // With both installed, EMI replaces JEI's screens and reads JEI's content: hiding it in JEI too would only
            // keep EMI from bringing it back.
            ChaptersEmiView.onLockedContentChanged(ClientStageIndices.hidden(RegistryContentCatalog.INSTANCE));
            return;
        }
        if (!ModList.get().isLoaded("jei")) {
            return;
        }
        ClientStageView.Hidden hidden = ClientStageIndices.hidden(RegistryContentCatalog.INSTANCE);
        long started = System.nanoTime();
        ChaptersJeiPlugin.onLockedIngredientsChanged(
                new LinkedHashSet<>(hidden.of(ContentKind.ITEM)),
                hidden.of(ContentKind.FLUID),
                hidden.of(ContentKind.CHEMICAL),
                hidden.of(ContentKind.RECIPE)
        );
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
