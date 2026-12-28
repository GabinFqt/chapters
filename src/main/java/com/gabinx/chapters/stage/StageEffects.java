package com.gabinx.chapters.stage;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * What the core needs done when stages or locks change, without knowing who sends packets or checks inventories.
 * {@link StageChanges} and {@link StageManager} decide when and in which order. Put in place once, with
 * {@link StageChanges#connect}, while the mod is constructed.
 */
public interface StageEffects {
    /** Until the mod is constructed, and in unit tests. */
    StageEffects NONE = new StageEffects() {
        @Override
        public void sendStages(ServerPlayer player) {
        }

        @Override
        public void sendStageChange(ServerPlayer player, ResourceLocation stage, boolean added) {
        }

        @Override
        public void broadcastLocks() {
        }

        @Override
        public void enforceLocks(ServerPlayer player) {
        }
    };

    /** Tells the client of this player all the stages they now have. */
    void sendStages(ServerPlayer player);

    /** Tells the client of this player about one stage. */
    void sendStageChange(ServerPlayer player, ResourceLocation stage, boolean added);

    /** Tells every client what is now locked. Does nothing while no server runs. */
    void broadcastLocks();

    /** Applies the locks at once to what the player already holds and to where they are. */
    void enforceLocks(ServerPlayer player);
}
