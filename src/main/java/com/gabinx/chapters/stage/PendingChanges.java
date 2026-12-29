package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.api.event.StageEvent;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Stages to give to players who are away, or to take from them, at their next login. Their own file is not touched: a
 * copy that is read, changed and written again next to the game would lose whatever another mod does to it meanwhile,
 * and nobody would hear about the stage. This way {@code requires}, the events and the locks work as for anybody.
 * <p>
 * An addition that is refused at that login stays here, and is tried again at the next ones: the operator who asked for
 * it was told that it would be made.
 * <p>
 * A stage that a player has earned too early waits here as well, until they have what it requires.
 */
public final class PendingChanges extends SavedData {
    private static final String FILE = "chapters_pending_changes";
    private static final Factory<PendingChanges> FACTORY = new Factory<>(PendingChanges::new, PendingChanges::load);
    private static final String STAGE = "stage";
    private static final String ADD = "add";
    private static final String REFUSED = "refused";
    private static final String EARNED = "earned";

    enum Change {
        ADD,
        /** An addition that did not work at the last login. */
        ADD_REFUSED,
        /** What {@code grantedBy} gave before the player had all that the stage requires. */
        ADD_EARNED,
        REMOVE
    }

    /** By player, in the order of the commands: a stage may require the one before it. */
    private final Map<UUID, Map<ResourceLocation, Change>> byPlayer = new HashMap<>();

    static PendingChanges get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE);
    }

    /** The last command for a stage is the one that counts. */
    void put(UUID player, ResourceLocation stage, Change change) {
        Map<ResourceLocation, Change> changes = byPlayer.computeIfAbsent(player, id -> new LinkedHashMap<>());
        changes.remove(stage);
        changes.put(stage, change);
        setDirty();
    }

    Map<ResourceLocation, Change> take(UUID player) {
        Map<ResourceLocation, Change> changes = byPlayer.remove(player);
        if (changes == null) {
            return Map.of();
        }
        setDirty();
        return changes;
    }

    /** The player got or lost the stage in another way, or an operator has changed their mind. */
    private boolean forget(UUID player, ResourceLocation stage) {
        Map<ResourceLocation, Change> changes = byPlayer.get(player);
        if (changes == null || changes.remove(stage) == null) {
            return false;
        }
        if (changes.isEmpty()) {
            byPlayer.remove(player);
        }
        setDirty();
        return true;
    }

    public static void onStageAdded(StageEvent.Added event) {
        forget(event.getEntity(), event.getStage());
        giveEarned(event.getEntity());
    }

    /** For a stage that the player has earned and cannot have yet. */
    public static void keepEarned(ServerPlayer player, ResourceLocation stage) {
        PendingChanges pending = get(player.server);
        if (!pending.of(player.getUUID()).containsKey(stage)) {
            pending.put(player.getUUID(), stage, Change.ADD_EARNED);
        }
    }

    /** The stage they just got may be the last one that another one waited for. */
    private static void giveEarned(ServerPlayer player) {
        // A copy: each stage that is added leaves the list, and may bring the next one.
        for (Map.Entry<ResourceLocation, Change> change : List.copyOf(get(player.server).of(player.getUUID()).entrySet())) {
            if (change.getValue() == Change.ADD_EARNED && StageChanges.missingRequirements(
                    change.getKey(), EffectiveStages.view(player)).isEmpty()) {
                StageChanges.add(player, change.getKey());
            }
        }
    }

    private Map<ResourceLocation, Change> of(UUID player) {
        return byPlayer.getOrDefault(player, Map.of());
    }

    public static void onStageRemoved(StageEvent.Removed event) {
        forget(event.getEntity(), event.getStage());
    }

    /** @return whether the stage was still to be added to this player */
    public static boolean forget(ServerPlayer player, ResourceLocation stage) {
        return get(player.server).forget(player.getUUID(), stage);
    }

    /**
     * At login, once the player and their client know the stages they had. Costs one lookup when nothing waits.
     *
     * @return the stages that are refused for the first time, for the operators
     */
    public static List<ResourceLocation> apply(ServerPlayer player) {
        PendingChanges pending = get(player.server);
        Map<ResourceLocation, Change> changes = pending.take(player.getUUID());
        List<ResourceLocation> refused = new ArrayList<>();
        boolean anyAdded = false;
        for (Map.Entry<ResourceLocation, Change> change : changes.entrySet()) {
            ResourceLocation stage = change.getKey();
            boolean add = change.getValue() != Change.REMOVE;
            if (change.getValue() == Change.ADD_EARNED) {
                pending.put(player.getUUID(), stage, Change.ADD_EARNED);
                continue;
            }
            boolean changed = add ? StageChanges.add(player, stage) : StageChanges.remove(player, stage);
            if (add && !EffectiveStages.has(player, stage)) {
                refused.add(stage);
                continue;
            }
            anyAdded |= add && changed;
            log(player, stage, add, changed);
        }
        // One that waited longer can require one that came after it.
        while (anyAdded && !refused.isEmpty()) {
            anyAdded = refused.removeIf(stage -> {
                boolean added = StageChanges.add(player, stage);
                if (added) {
                    log(player, stage, true, true);
                }
                return added;
            });
        }
        refused.forEach(stage -> pending.put(player.getUUID(), stage, Change.ADD_REFUSED));
        refused.removeIf(stage -> changes.get(stage) == Change.ADD_REFUSED);
        refused.forEach(stage -> Chapters.LOGGER.warn(
                "Stage {} was refused to {}, for whom a command asked it while they were away. {} It is tried again at each login",
                stage, player.getGameProfile().getName(), reason(stage)));
        // Their party may have got the rest while they were away.
        giveEarned(player);
        return refused;
    }

    private static void log(ServerPlayer player, ResourceLocation stage, boolean add, boolean changed) {
        Chapters.LOGGER.info("Stage {} {} {}, as a command asked while they were away{}", stage,
                add ? "added to" : "removed from", player.getGameProfile().getName(), changed ? "" : ": nothing changed");
    }

    private static String reason(ResourceLocation stage) {
        Set<ResourceLocation> required = StageChanges.requirements(stage);
        return required.isEmpty() ? "Another mod refused it." : "It requires " + required + ".";
    }

    /** One line for each stage that a player should have got at login and was refused. */
    public static List<String> refused(MinecraftServer server) {
        List<String> lines = new ArrayList<>();
        get(server).byPlayer.forEach((player, changes) -> changes.forEach((stage, change) -> {
            if (change == Change.ADD_REFUSED) {
                lines.add(stage + " for " + PlayerNames.of(server, player) + ". " + reason(stage));
            }
        }));
        return lines;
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
                        loaded.put(player, stage, !change.getBoolean(ADD) ? Change.REMOVE
                                : change.getBoolean(EARNED) ? Change.ADD_EARNED
                                : change.getBoolean(REFUSED) ? Change.ADD_REFUSED : Change.ADD);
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
            changes.forEach((stage, change) -> {
                CompoundTag entry = new CompoundTag();
                entry.putString(STAGE, stage.toString());
                entry.putBoolean(ADD, change != Change.REMOVE);
                if (change == Change.ADD_REFUSED) {
                    entry.putBoolean(REFUSED, true);
                }
                if (change == Change.ADD_EARNED) {
                    entry.putBoolean(EARNED, true);
                }
                list.add(entry);
            });
            tag.put(player.toString(), list);
        });
        return tag;
    }
}
