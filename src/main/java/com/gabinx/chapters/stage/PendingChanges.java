package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Stages to give to players who are away, or to take from them, at their next login. Their own file is not touched: a
 * copy that is read, changed and written again next to the game would lose whatever another mod does to it meanwhile,
 * and nobody would hear about the stage. This way {@code requires}, the events and the locks work as for anybody.
 */
public final class PendingChanges extends SavedData {
    private record Change(Identifier stage, boolean add) {
        static final Codec<Change> CODEC = RecordCodecBuilder.create(change -> change.group(
                Identifier.CODEC.fieldOf("stage").forGetter(Change::stage),
                Codec.BOOL.fieldOf("add").forGetter(Change::add)).apply(change, Change::new));
    }

    /** One damaged entry costs that player alone: the game logs the error and keeps the others. */
    static final Codec<PendingChanges> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Change.CODEC.listOf())
            .xmap(PendingChanges::new, PendingChanges::saved);
    private static final SavedDataType<PendingChanges> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Chapters.MOD_ID, "pending_changes"), PendingChanges::new, CODEC);

    /** By player, in the order of the commands: a stage may require the one before it. {@code true} to add it. */
    private final Map<UUID, Map<Identifier, Boolean>> byPlayer = new HashMap<>();

    PendingChanges() {
    }

    private PendingChanges(Map<UUID, List<Change>> saved) {
        saved.forEach((player, changes) -> changes.forEach(change -> put(player, change.stage, change.add)));
        setDirty(false);
    }

    static PendingChanges get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    /** The last command for a stage is the one that counts. */
    void put(UUID player, Identifier stage, boolean add) {
        Map<Identifier, Boolean> changes = byPlayer.computeIfAbsent(player, id -> new LinkedHashMap<>());
        changes.remove(stage);
        changes.put(stage, add);
        setDirty();
    }

    Map<Identifier, Boolean> take(UUID player) {
        Map<Identifier, Boolean> changes = byPlayer.remove(player);
        if (changes == null) {
            return Map.of();
        }
        setDirty();
        return changes;
    }

    /** At login, once the player and their client know the stages they had. Costs one lookup when nothing waits. */
    public static void apply(ServerPlayer player) {
        get(player.level().getServer()).take(player.getUUID()).forEach((stage, add) -> {
            boolean changed = add ? StageChanges.add(player, stage) : StageChanges.remove(player, stage);
            Chapters.LOGGER.info("Stage {} {} {}, as a command asked while they were away{}", stage,
                    add ? "added to" : "removed from", player.getGameProfile().name(), changed ? "" : ": nothing changed");
        });
    }

    private Map<UUID, List<Change>> saved() {
        Map<UUID, List<Change>> saved = new HashMap<>();
        byPlayer.forEach((player, changes) -> saved.put(player,
                changes.entrySet().stream().map(change -> new Change(change.getKey(), change.getValue())).toList()));
        return saved;
    }
}
