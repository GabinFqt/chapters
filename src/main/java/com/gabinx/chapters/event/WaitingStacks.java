package com.gabinx.chapters.event;

import com.gabinx.chapters.Chapters;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

//? if <26 {
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
//?} else {
/*import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.saveddata.SavedDataType;
*///?}

/**
 * Which stacks on the ground wait for which player, in every dimension and also where nothing is loaded. Such a stack
 * never despawns, so a player who walks away and gets a locked item again would otherwise leave more of them for ever.
 * <p>
 * A stack can also go without a word: somebody deletes a region file, or the server stops before it has written the chunk.
 * So one that nobody has seen for a day of server time gives its place to another one when the limit is reached. If it
 * still exists after all, it counts again as soon as its chunk loads.
 */
public final class WaitingStacks extends SavedData {
    /** One damaged entry costs that player alone: the game logs the error and keeps the others. */
    //? if <26 {
    private static final String FILE = "chapters_waiting_stacks";
    private static final Factory<WaitingStacks> FACTORY = new Factory<>(WaitingStacks::new, WaitingStacks::load);
    //?} else {
    /*static final Codec<WaitingStacks> CODEC = Codec.unboundedMap(
                    UUIDUtil.STRING_CODEC, Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG))
            .xmap(WaitingStacks::new, WaitingStacks::saved);
    private static final SavedDataType<WaitingStacks> TYPE = new SavedDataType<>(
            ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "waiting_stacks"), WaitingStacks::new, CODEC);
    *///?}
    /** For each player: three full inventories fit. What comes after goes to {@link ReturnedItems}. */
    static final int MAX_FOR_PLAYER = 128;

    /** In ticks. Long enough that nobody can leave many more stacks than the limit in chunks that are not loaded. */
    static final long FORGOTTEN_AFTER = 24 * 60 * 60 * 20;

    /** For each owner the ids of the stacks, with the game time at which each was last seen to exist. */
    private final Map<UUID, Map<UUID, Long>> byOwner = new HashMap<>();

    //? if <26 {
    static WaitingStacks get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE);
    //?} else {
    /*WaitingStacks() {
    }

    private WaitingStacks(Map<UUID, Map<UUID, Long>> saved) {
        saved.forEach((owner, waiting) -> byOwner.put(owner, new HashMap<>(waiting)));
    }

    static WaitingStacks get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    *///?}
    }

    /** Fires for every entity that goes away. Not destroyed means that its chunk unloads or that it changes dimension. */
    public static void onLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof ItemEntity entity
                && entity.getRemovalReason() != null
                && event.getLevel() instanceof ServerLevel level
                && LockedDrops.isKeptForOwner(entity)) {
            if (entity.getRemovalReason().shouldDestroy()) {
                get(level.getServer()).remove(entity.getTarget(), entity.getUUID());
            } else {
                get(level.getServer()).add(entity.getTarget(), entity.getUUID(), level.getGameTime());
            }
        }
    }

    /** Fires for every entity that appears, also with its chunk. A stack that the lock throws out now is not marked yet. */
    public static void onJoinLevel(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof ItemEntity entity
                && event.getLevel() instanceof ServerLevel level
                && LockedDrops.isKeptForOwner(entity)) {
            get(level.getServer()).add(entity.getTarget(), entity.getUUID(), level.getGameTime());
        }
    }

    static boolean hasRoom(ServerPlayer owner) {
        //? if <26 {
        MinecraftServer server = owner.server;
        //?} else {
        /*MinecraftServer server = owner.level().getServer();
        *///?}
        return get(server).hasRoom(owner.getUUID(), server.overworld().getGameTime(), stack -> {
            for (ServerLevel level : server.getAllLevels()) {
                if (level.getEntity(stack) != null) {
                    return true;
                }
            }
            return false;
        });
    }

    /** @param isLoaded whether a stack with this id lies in a loaded chunk. Only asked at the limit, about old ones */
    boolean hasRoom(UUID owner, long now, Predicate<UUID> isLoaded) {
        Map<UUID, Long> waiting = byOwner.get(owner);
        if (waiting == null || waiting.size() < MAX_FOR_PLAYER) {
            return true;
        }
        Iterator<Map.Entry<UUID, Long>> stacks = waiting.entrySet().iterator();
        while (stacks.hasNext()) {
            Map.Entry<UUID, Long> stack = stacks.next();
            // Later than now when somebody has put an older level.dat back.
            boolean isLater = stack.getValue() > now;
            if (!isLater && now - stack.getValue() < FORGOTTEN_AFTER) {
                continue;
            }
            if (isLater || isLoaded.test(stack.getKey())) {
                stack.setValue(now);
            } else {
                stacks.remove();
            }
            setDirty();
        }
        return waiting.size() < MAX_FOR_PLAYER;
    }

    void add(UUID owner, UUID stack, long now) {
        byOwner.computeIfAbsent(owner, id -> new HashMap<>()).put(stack, now);
        setDirty();
    }

    private void remove(UUID owner, UUID stack) {
        Map<UUID, Long> waiting = byOwner.get(owner);
        if (waiting != null && waiting.remove(stack) != null) {
            if (waiting.isEmpty()) {
                byOwner.remove(owner);
            }
            setDirty();
        }
    }

    //? if <26 {
    static WaitingStacks load(CompoundTag tag, HolderLookup.Provider registries) {
        WaitingStacks loaded = new WaitingStacks();
        for (String key : tag.getAllKeys()) {
            try {
                Map<UUID, Long> waiting = new HashMap<>();
                CompoundTag stacks = tag.getCompound(key);
                for (String stack : stacks.getAllKeys()) {
                    waiting.put(UUID.fromString(stack), stacks.getLong(stack));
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
            CompoundTag stacks = new CompoundTag();
            waiting.forEach((stack, seen) -> stacks.putLong(stack.toString(), seen));
            tag.put(owner.toString(), stacks);
        });
        return tag;
    //?} else {
    /*private Map<UUID, Map<UUID, Long>> saved() {
        return byOwner;
    *///?}
    }
}
