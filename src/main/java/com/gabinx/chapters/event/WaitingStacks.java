package com.gabinx.chapters.event;

import com.gabinx.chapters.Chapters;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Which stacks on the ground wait for which player, in every dimension and also where nothing is loaded. Such a stack
 * never despawns, so a player who walks away and gets a locked item again would otherwise leave more of them for ever.
 */
public final class WaitingStacks extends SavedData {
    private static final String FILE = "chapters_waiting_stacks";
    private static final Factory<WaitingStacks> FACTORY = new Factory<>(WaitingStacks::new, WaitingStacks::load);
    /** For each player: three full inventories fit. What comes after goes to {@link ReturnedItems}. */
    static final int MAX_FOR_PLAYER = 128;

    private final Map<UUID, Set<UUID>> byOwner = new HashMap<>();

    static WaitingStacks get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE);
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

    static WaitingStacks load(CompoundTag tag, HolderLookup.Provider registries) {
        WaitingStacks loaded = new WaitingStacks();
        for (String key : tag.getAllKeys()) {
            try {
                Set<UUID> waiting = new HashSet<>();
                for (Tag entry : tag.getList(key, Tag.TAG_INT_ARRAY)) {
                    waiting.add(NbtUtils.loadUUID(entry));
                }
                loaded.byOwner.put(UUID.fromString(key), waiting);
            } catch (IllegalArgumentException e) {
                Chapters.LOGGER.warn("Ignored an entry of {} that cannot be read: {}", FILE, key);
            }
        }
        return loaded;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        byOwner.forEach((owner, waiting) -> {
            ListTag list = new ListTag();
            waiting.forEach(id -> list.add(NbtUtils.createUUID(id)));
            tag.put(owner.toString(), list);
        });
        return tag;
    }
}
