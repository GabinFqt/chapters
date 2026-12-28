package com.gabinx.chapters.network;

import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Sends stages and lock indices to clients. Internal: Chapters calls it after each change, so other mods never need to.
 */
public final class StageSync {
    private StageSync() {
    }

    /** Stages and lock indices, for a client that has neither yet. */
    public static void sendAll(ServerPlayer player) {
        sendStages(player);
        sendIndices(player);
    }

    /**
     * Sends only the player's full stage set. Use when stages changed but the lock indices did not (team stage
     * change, party join or leave): the index payload can be large and the client already has it.
     */
    public static void sendStages(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new ClientboundStagesPayload(EffectiveStages.view(player)));
    }

    /** Sends one stage that the player gained or lost. */
    public static void sendStageChange(ServerPlayer player, ResourceLocation stage, boolean added) {
        PacketDistributor.sendToPlayer(player, new ClientboundStageDeltaPayload(stage, added));
    }

    /**
     * Sends the lock index of every kind that clients need so the recipe viewer on a
     * dedicated-server client can evaluate locks for content defined only on the server (datapack JSON, KubeJS
     * {@code defineStage}, etc.).
     */
    public static void sendIndices(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, currentIndicesPayload());
    }

    /** Broadcast after stage definition rebuild (datapack reload, KubeJS flush, etc.). */
    public static void broadcastIndices() {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        var payload = currentIndicesPayload();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PacketDistributor.sendToPlayer(p, payload);
        }
    }

    private static ClientboundStageIndicesPayload currentIndicesPayload() {
        return new ClientboundStageIndicesPayload(StageManager.get().book().index());
    }
}
