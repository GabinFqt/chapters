package com.gabinx.chapters.compat;

import com.gabinx.chapters.compat.jei.ChaptersJeiModPlugin;
import com.gabinx.chapters.hook.InstalledMods;
import com.gabinx.chapters.stage.ClientStageCache;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

//? if <26 {
import com.gabinx.chapters.compat.emi.ChaptersEmiView;
//?}

/**
 * Client-only registration so dedicated servers never classload {@link ClientTickEvent} and the like.
 */
public final class RecipeViewerClientHooks {
    private RecipeViewerClientHooks() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(RecipeViewerClientHooks::onClientTick);
        NeoForge.EVENT_BUS.addListener(RecipeViewerClientHooks::onLoggingOut);
        //? if <26 {
        if (InstalledMods.isUsable("emi")) {
            NeoForge.EVENT_BUS.addListener(ChaptersEmiView::onClientTick);
        } else if (InstalledMods.isUsable("jei")) {
        //?} else {
        /*if (InstalledMods.isUsable("jei")) {
        *///?}
            NeoForge.EVENT_BUS.addListener(ChaptersJeiModPlugin::onClientTick);
        }
    }

    /**
     * The recipe viewers need no refresh here. JEI stops with the world and its plugin forgets everything; EMI keeps
     * what it hides until the next server's data arrives, and then only applies the difference; REI makes its list again
     * for each server and tells its plugin.
     */
    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientStageCache.forgetServer();
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        RecipeViewerCompat.flushScheduled();
        RecipeViewerCompat.tellOperator();
    }
}
