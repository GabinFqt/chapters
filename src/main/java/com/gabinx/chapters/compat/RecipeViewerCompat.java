package com.gabinx.chapters.compat;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.compat.jei.ChaptersJeiModPlugin;
import com.gabinx.chapters.compat.rei.ChaptersReiView;
import com.gabinx.chapters.event.LoadingProblems;
import com.gabinx.chapters.hook.InstalledMods;
import com.gabinx.chapters.logic.ClientRefreshCoalescer;
import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.stage.ClientStageIndices;
import com.gabinx.chapters.stage.RegistryContentCatalog;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

//? if <26 {
import com.gabinx.chapters.compat.emi.ChaptersEmiView;
//?} else {
/*import net.minecraft.server.permissions.Permissions;
*///?}

public final class RecipeViewerCompat {
    private static final ClientRefreshCoalescer COALESCER = new ClientRefreshCoalescer(RecipeViewerCompat::applyNow);

    private static final int TICKS_BEFORE_TELLING = 40;
    /** EMI loads on its own thread. */
    private static final Queue<String> untold = new ConcurrentLinkedQueue<>();

    private RecipeViewerCompat() {
    }

    /**
     * Reports that a viewer has not the insides that Chapters reads, and what is slower because of it. The log and
     * {@code /chapters problems} have it, and somebody who can act on it reads it in chat.
     */
    public static void worksSlower(String what, @Nullable Throwable cause) {
        if (LoadingProblems.worksSlower(what)) {
            Chapters.LOGGER.warn(what, cause);
            untold.add(what);
        }
    }

    /** At a tick and not at once: a viewer may start before the server has said whether this player is an operator. */
    static void tellOperator() {
        Minecraft minecraft = Minecraft.getInstance();
        if (untold.isEmpty() || minecraft.player == null || minecraft.player.tickCount < TICKS_BEFORE_TELLING) {
            return;
        }
        if (minecraft.hasSingleplayerServer() || minecraft.player.hasPermissions(2)) {
            //? if <26 {
            untold.forEach(what -> minecraft.player.displayClientMessage(Component.translatable("chapters.problems.slower", what), false));
            //?} else {
            /*untold.forEach(what -> minecraft.player.sendSystemMessage(Component.translatable("chapters.problems.slower", what)));
            *///?}
        }
        untold.clear();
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
        //? if <26 {
        boolean emi = InstalledMods.isUsable("emi");
        //?}
        boolean jei = InstalledMods.isUsable("jei");
        boolean rei = InstalledMods.isUsable("roughlyenoughitems");
        //? if <26 {
        if (!emi && !jei && !rei) {
        //?} else {
        /*if (!jei && !rei) {
        *///?}
            return;
        }
        ClientStageView.Hidden hidden = ClientStageIndices.hidden(RegistryContentCatalog.INSTANCE);
        if (rei) {
            // REI draws its own list next to that of another viewer, and reads nothing from it.
            ChaptersReiView.onLockedContentChanged(hidden);
        //? if <26 {
        }
        if (emi) {
            // With both installed, EMI replaces JEI's screens and reads JEI's content: hiding it in JEI too would only
            // keep EMI from bringing it back.
            ChaptersEmiView.onLockedContentChanged(hidden);
            return;
        //?}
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
