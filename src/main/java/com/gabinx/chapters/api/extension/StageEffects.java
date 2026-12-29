package com.gabinx.chapters.api.extension;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * What has to be done when stages or locks change. Chapters registers the first one, which syncs the clients and checks
 * inventories, dimensions and screens; the others follow in the order they were registered. For a mod that locks content
 * of its own, and has to act at once when a player loses it. To only hear about stages, listen to
 * {@link com.gabinx.chapters.api.event.StageEvent}.
 * <p>
 * Called on the server thread, never on a tick.
 */
public interface StageEffects {
    /** The stages of this player are others now. Any number of them may have changed. */
    default void sendStages(ServerPlayer player) {
    }

    /** This player has gained or lost one stage. */
    default void sendStageChange(ServerPlayer player, ResourceLocation stage, boolean added) {
    }

    /** Other content may be locked than before, for everybody. Also called while no server runs. */
    default void broadcastLocks() {
    }

    /**
     * Apply the locks at once to what the player already holds and to where they are. After a loss or a change of the
     * locks, not after a gain: more stages never lock anything.
     */
    default void enforceLocks(ServerPlayer player) {
    }
}
