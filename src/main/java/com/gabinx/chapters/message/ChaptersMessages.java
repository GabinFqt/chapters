package com.gabinx.chapters.message;

import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Plugs this package into the game, and empties it when a server stops. */
public final class ChaptersMessages {
    private ChaptersMessages() {
    }

    public static void register(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener(StageNames::registerPayload);
        gameBus.addListener(StageNames::onDatapackSync);
        // Last, to see what every other listener has decided.
        gameBus.addListener(EventPriority.LOWEST, LockMessages::onPickup);
        gameBus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> LockMessages.forget(event.getEntity().getUUID()));
        gameBus.addListener(UnknownGrants::onStageAdded);
        gameBus.addListener((ServerStoppedEvent event) -> forgetServer());
    }

    static void forgetServer() {
        StageNames.forgetServer();
        LockMessages.forgetServer();
        UnknownGrants.forgetServer();
    }
}
