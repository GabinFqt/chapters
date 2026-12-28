package com.gabinx.chapters.network;

import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sends stages and lock indices to clients. Internal: Chapters calls it after each change, so other mods never need to.
 */
public final class StageSync {
    /** Players who were offered the index and may still ask for it, once. */
    private static final Set<UUID> OFFERED = ConcurrentHashMap.newKeySet();

    /** The index of the book, encoded at most once for each rebuild. */
    private static LockIndex encodedFrom;
    private static EncodedLockIndex encoded;

    private StageSync() {
    }

    /**
     * For a client that has just joined: its stages, and the hash of the lock index. The index of a large pack weighs
     * hundreds of kilobytes, and most players come back with the one they were sent last time. In a single-player
     * world nothing is encoded, so the index goes directly.
     */
    public static void sendLogin(ServerPlayer player) {
        sendStages(player);
        if (player.connection.getConnection().isMemoryConnection()) {
            sendIndices(player);
            return;
        }
        OFFERED.add(player.getUUID());
        PacketDistributor.sendToPlayer(player, new ClientboundIndexOfferPayload(currentIndex().hash()));
    }

    /** One answer per offer, so that a client cannot make the server send the index over and over. */
    public static void answerIndexRequest(ServerPlayer player) {
        if (OFFERED.remove(player.getUUID())) {
            sendIndices(player);
        }
    }

    public static void forget(ServerPlayer player) {
        OFFERED.remove(player.getUUID());
    }

    public static synchronized void forgetServer() {
        OFFERED.clear();
        encodedFrom = null;
        encoded = null;
    }

    /** Stages and the whole lock index. */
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
        // Everybody gets it now: a request still on its way has its answer.
        OFFERED.clear();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PacketDistributor.sendToPlayer(p, payload);
        }
    }

    private static ClientboundStageIndicesPayload currentIndicesPayload() {
        return new ClientboundStageIndicesPayload(currentIndex());
    }

    /** What a player who joins now is offered. */
    public static synchronized EncodedLockIndex currentIndex() {
        LockIndex current = StageManager.get().book().index();
        if (encodedFrom != current) {
            encoded = EncodedLockIndex.of(current);
            encodedFrom = current;
        }
        return encoded;
    }
}
