package com.gabinx.chapters.event;

import com.gabinx.chapters.compat.ftb.FtbCompat;
import com.gabinx.chapters.compat.kubejs.ChaptersKubeJSBridge;
import com.gabinx.chapters.network.StageSync;
import com.gabinx.chapters.stage.StageChanges;
import com.gabinx.chapters.stage.StageManager;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Empties everything the mod keeps in static fields about one server. A game client opens several worlds in one run,
 * and nothing of the last one may count in the next. What belongs to one player also goes when they leave, in
 * {@link PlayerJoinHandler#onLogout}. The client side of this is {@code RecipeViewerClientHooks}.
 */
public final class ServerStopHandler {
    private ServerStopHandler() {
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        forgetServer();
    }

    public static void forgetServer() {
        ChaptersKubeJSBridge.forgetServer();
        FtbCompat.forgetServer();
        StageManager.get().forgetServer();
        StageChanges.forgetServer();
        StageSync.forgetServer();
        LoadingProblems.forgetServer();
        CraftRefund.forgetServer();
        CarriedContainers.forgetServer();
        PickupHandler.forgetServer();
        UnenforcedRecipes.forgetServer();
    }
}
