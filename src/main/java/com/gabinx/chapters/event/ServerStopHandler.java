package com.gabinx.chapters.event;

import com.gabinx.chapters.stage.GenericGate;
import com.gabinx.chapters.stage.ServerState;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Lets go of everything the mod knows about a server, which is all in {@link ServerState}. What belongs to one player
 * also goes when they leave, in {@link PlayerJoinHandler#onLogout}. The client side of this is
 * {@code RecipeViewerClientHooks}.
 */
public final class ServerStopHandler {
    private ServerStopHandler() {
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        GenericGate.stop();
        ServerState.drop();
    }
}
