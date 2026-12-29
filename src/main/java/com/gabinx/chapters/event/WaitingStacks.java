package com.gabinx.chapters.event;

import com.gabinx.chapters.Chapters;
import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Which stacks on the ground wait for which player, in every dimension and also where nothing is loaded. Such a stack
 * never despawns, so a player who walks away and gets a locked item again would otherwise leave more of them for ever.
 */
public final class WaitingStacks extends SavedData {
    /** One damaged entry costs that player alone: the game logs the error and keeps the others. */
    static final Codec<WaitingStacks> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.CODEC.listOf())
            .xmap(WaitingStacks::new, WaitingStacks::saved);
    private static final SavedDataType<WaitingStacks> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Chapters.MOD_ID, "waiting_stacks"), WaitingStacks::new, CODEC);
    /** For each player: three full inventories fit. What comes after goes to {@link ReturnedItems}. */
    static final int MAX_FOR_PLAYER = 128;

    private final Map<UUID, Set<UUID>> byOwner = new HashMap<>();

    private WaitingStacks() {
    }

    private WaitingStacks(Map<UUID, List<UUID>> saved) {
        saved.forEach((owner, waiting) -> byOwner.put(owner, new HashSet<>(waiting)));
    }

    static WaitingStacks get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    /** Fires for every entity that goes away. Not destroyed means that its chunk unloads or that it changes dimension. */
    public static void onLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof ItemEntity entity
                && entity.getTarget() != null
                && entity.getRemovalReason() != null
                && entity.getRemovalReason().shouldDestroy()
                && event.getLevel().getServer() != null
                && InventoryAuditor.wasDroppedByLock(entity)) {
            get(event.getLevel().getServer()).remove(entity.getTarget(), entity);
        }
    }

    boolean hasRoom(UUID owner) {
        Set<UUID> waiting = byOwner.get(owner);
        return waiting == null || waiting.size() < MAX_FOR_PLAYER;
    }

    void add(UUID owner, Entity stack) {
        if (byOwner.computeIfAbsent(owner, id -> new HashSet<>()).add(stack.getUUID())) {
            setDirty();
        }
    }

    private void remove(UUID owner, Entity stack) {
        Set<UUID> waiting = byOwner.get(owner);
        if (waiting != null && waiting.remove(stack.getUUID())) {
            if (waiting.isEmpty()) {
                byOwner.remove(owner);
            }
            setDirty();
        }
    }

    private Map<UUID, List<UUID>> saved() {
        Map<UUID, List<UUID>> saved = new HashMap<>();
        byOwner.forEach((owner, waiting) -> saved.put(owner, List.copyOf(waiting)));
        return saved;
    }
}
