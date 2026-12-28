package com.gabinx.chapters.compat;

import com.gabinx.chapters.stage.ClientStageCache;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Client-only registration so dedicated servers never classload {@link ClientTickEvent} and the like.
 */
public final class RecipeViewerClientHooks {
    private RecipeViewerClientHooks() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(RecipeViewerClientHooks::onClientTick);
        NeoForge.EVENT_BUS.addListener(RecipeViewerClientHooks::onLoggingOut);
    }

    /** JEI needs no refresh here: it stops with the world, and its plugin forgets everything. */
    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientStageCache.forgetServer();
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        RecipeViewerCompat.flushScheduled();
    }
}
