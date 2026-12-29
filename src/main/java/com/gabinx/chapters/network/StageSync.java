package com.gabinx.chapters.network;

import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sends stages and lock indices to clients. Internal: Chapters calls it after each change, so other mods never need to.
 */
public final class StageSync {
    private static final ServerState.Part<Sent> SENT = ServerState.part(Sent::new);

    /** What the clients of one server have. */
    private static final class Sent {
        /** Players who were offered the index, or sent a change of it, and may still ask for the whole of it, once. */
        final Set<UUID> offered = ConcurrentHashMap.newKeySet();

        /** The index that each online player was last sent or offered, so a reload that locks the same content sends nothing. */
        final Map<UUID, EncodedLockIndex> known = new ConcurrentHashMap<>();

        /** The index of the book, encoded at most once for each change of what clients get. */
        private LockIndex encodedFrom;
        private EncodedLockIndex encoded;

        synchronized EncodedLockIndex encoded(LockIndex current) {
            if (encodedFrom != current) {
                EncodedLockIndex next = EncodedLockIndex.of(current);
                // Equal locks keep the same object, with the bytes and the hash it already has.
                if (encoded == null || !encoded.index().equals(next.index())) {
                    encoded = next;
                }
                encodedFrom = current;
            }
            return encoded;
        }
    }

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
        EncodedLockIndex index = currentIndex();
        SENT.get().offered.add(player.getUUID());
        SENT.get().known.put(player.getUUID(), index);
        PacketDistributor.sendToPlayer(player, new ClientboundIndexOfferPayload(index.hash()));
    }

    /** One answer per offer, so that a client cannot make the server send the index over and over. */
    public static void answerIndexRequest(ServerPlayer player) {
        if (SENT.get().offered.remove(player.getUUID())) {
            sendIndices(player);
        }
    }

    public static void forget(ServerPlayer player) {
        SENT.get().offered.remove(player.getUUID());
        SENT.get().known.remove(player.getUUID());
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
        EncodedLockIndex index = currentIndex();
        SENT.get().known.put(player.getUUID(), index);
        PacketDistributor.sendToPlayer(player, new ClientboundStageIndicesPayload(index));
    }

    /**
     * After a rebuild of the stage definitions (datapack reload, KubeJS flush, etc.): each player gets what changed since
     * the index that they have. Most reloads change no lock, and then nobody gets anything.
     */
    public static void broadcastChangedIndices() {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        Sent sent = SENT.get();
        EncodedLockIndex current = currentIndex();
        // Nearly always one entry: everybody online has the index of the last reload.
        Map<EncodedLockIndex, ClientboundIndexChangePayload> changes = new HashMap<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            EncodedLockIndex known = sent.known.get(player.getUUID());
            if (known == current) {
                continue;
            }
            // A single-player world hands over the index itself: nothing is encoded there.
            if (known == null || player.connection.getConnection().isMemoryConnection()) {
                sendIndices(player);
                continue;
            }
            // Also for a client that has not said yet that it lacks the index it was offered: it asks now, or has asked.
            sent.offered.add(player.getUUID());
            sent.known.put(player.getUUID(), current);
            PacketDistributor.sendToPlayer(player, changes.computeIfAbsent(known, from ->
                    new ClientboundIndexChangePayload(EncodedIndexChange.between(from, current))));
        }
    }

    /** What a player who joins now is offered. */
    public static EncodedLockIndex currentIndex() {
        return SENT.get().encoded(StageManager.get().book().index());
    }
}
