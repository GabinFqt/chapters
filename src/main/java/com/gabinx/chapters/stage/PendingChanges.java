package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Stages to give to players who are away, or to take from them, at their next login. Their own file is not touched: a
 * copy that is read, changed and written again next to the game would lose whatever another mod does to it meanwhile,
 * and nobody would hear about the stage. This way {@code requires}, the events and the locks work as for anybody.
 */
public final class PendingChanges extends SavedData {
    private static final String FILE = "chapters_pending_changes";
    private static final Factory<PendingChanges> FACTORY = new Factory<>(PendingChanges::new, PendingChanges::load);
    private static final String STAGE = "stage";
    private static final String ADD = "add";

    /** By player, in the order of the commands: a stage may require the one before it. {@code true} to add it. */
    private final Map<UUID, Map<ResourceLocation, Boolean>> byPlayer = new HashMap<>();

    static PendingChanges get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE);
    }

    /** The last command for a stage is the one that counts. */
    void put(UUID player, ResourceLocation stage, boolean add) {
        Map<ResourceLocation, Boolean> changes = byPlayer.computeIfAbsent(player, id -> new LinkedHashMap<>());
        changes.remove(stage);
        changes.put(stage, add);
        setDirty();
    }

    Map<ResourceLocation, Boolean> take(UUID player) {
        Map<ResourceLocation, Boolean> changes = byPlayer.remove(player);
        if (changes == null) {
            return Map.of();
        }
        setDirty();
        return changes;
    }

    /** At login, once the player and their client know the stages they had. Costs one lookup when nothing waits. */
    public static void apply(ServerPlayer player) {
        get(player.server).take(player.getUUID()).forEach((stage, add) -> {
            boolean changed = add ? StageChanges.add(player, stage) : StageChanges.remove(player, stage);
            Chapters.LOGGER.info("Stage {} {} {}, as a command asked while they were away{}", stage,
                    add ? "added to" : "removed from", player.getGameProfile().getName(), changed ? "" : ": nothing changed");
        });
    }

    static PendingChanges load(CompoundTag tag, HolderLookup.Provider registries) {
        PendingChanges loaded = new PendingChanges();
        for (String key : tag.getAllKeys()) {
            try {
                UUID player = UUID.fromString(key);
                for (Tag entry : tag.getList(key, Tag.TAG_COMPOUND)) {
                    CompoundTag change = (CompoundTag) entry;
                    ResourceLocation stage = ResourceLocation.tryParse(change.getString(STAGE));
                    if (stage != null) {
                        loaded.put(player, stage, change.getBoolean(ADD));
                    }
                }
            } catch (IllegalArgumentException e) {
                Chapters.LOGGER.warn("Ignored an entry of {} whose key is not a player id: {}", FILE, key);
            }
        }
        loaded.setDirty(false);
        return loaded;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        byPlayer.forEach((player, changes) -> {
            ListTag list = new ListTag();
            changes.forEach((stage, add) -> {
                CompoundTag change = new CompoundTag();
                change.putString(STAGE, stage.toString());
                change.putBoolean(ADD, add);
                list.add(change);
            });
            tag.put(player.toString(), list);
        });
        return tag;
    }
}
