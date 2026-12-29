package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.api.event.StageEvent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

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
    enum Change {
        ADD,
        /** An addition that did not work at the last login. */
        ADD_REFUSED,
        /** What {@code grantedBy} gave before the player had all that the stage requires. */
        ADD_EARNED,
        REMOVE
    }

    /** One change in the file, where the change has always been {@code add}, and what came later sits next to it. */
    private record Entry(Identifier stage, Change change) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(entry -> entry.group(
                Identifier.CODEC.fieldOf("stage").forGetter(Entry::stage),
                Codec.BOOL.fieldOf("add").forGetter(saved -> saved.change != Change.REMOVE),
                Codec.BOOL.optionalFieldOf("refused", false).forGetter(saved -> saved.change == Change.ADD_REFUSED),
                Codec.BOOL.optionalFieldOf("earned", false).forGetter(saved -> saved.change == Change.ADD_EARNED))
                .apply(entry, Entry::read));

        private static Entry read(Identifier stage, boolean add, boolean refused, boolean earned) {
            return new Entry(stage, !add ? Change.REMOVE
                    : earned ? Change.ADD_EARNED : refused ? Change.ADD_REFUSED : Change.ADD);
        }
    }

    /** One damaged entry costs that player alone: the game logs the error and keeps the others. */
    static final Codec<PendingChanges> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Entry.CODEC.listOf())
            .xmap(PendingChanges::new, PendingChanges::saved);
    private static final SavedDataType<PendingChanges> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Chapters.MOD_ID, "pending_changes"), PendingChanges::new, CODEC);

    /** By player, in the order of the commands: a stage may require the one before it. */
    private final Map<UUID, Map<Identifier, Change>> byPlayer = new HashMap<>();

    PendingChanges() {
    }

    private PendingChanges(Map<UUID, List<Entry>> saved) {
        saved.forEach((player, changes) -> changes.forEach(change -> put(player, change.stage, change.change)));
        setDirty(false);
    }

    static PendingChanges get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    /** The last command for a stage is the one that counts. */
    void put(UUID player, Identifier stage, Change change) {
        Map<Identifier, Change> changes = byPlayer.computeIfAbsent(player, id -> new LinkedHashMap<>());
        changes.remove(stage);
        changes.put(stage, change);
        setDirty();
    }

    Map<Identifier, Change> take(UUID player) {
        Map<Identifier, Change> changes = byPlayer.remove(player);
        if (changes == null) {
            return Map.of();
        }
        setDirty();
        return changes;
    }

    /** The player got or lost the stage in another way, or an operator has changed their mind. */
    private boolean forget(UUID player, Identifier stage) {
        Map<Identifier, Change> changes = byPlayer.get(player);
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
    public static void keepEarned(ServerPlayer player, Identifier stage) {
        PendingChanges pending = get(player.level().getServer());
        if (!pending.of(player.getUUID()).containsKey(stage)) {
            pending.put(player.getUUID(), stage, Change.ADD_EARNED);
        }
    }

    /** The stage they just got may be the last one that another one waited for. */
    private static void giveEarned(ServerPlayer player) {
        // A copy: each stage that is added leaves the list, and may bring the next one.
        for (Map.Entry<Identifier, Change> change : List.copyOf(get(player.level().getServer()).of(player.getUUID()).entrySet())) {
            if (change.getValue() == Change.ADD_EARNED && StageChanges.missingRequirements(
                    change.getKey(), EffectiveStages.view(player)).isEmpty()) {
                StageChanges.add(player, change.getKey());
            }
        }
    }

    private Map<Identifier, Change> of(UUID player) {
        return byPlayer.getOrDefault(player, Map.of());
    }

    public static void onStageRemoved(StageEvent.Removed event) {
        forget(event.getEntity(), event.getStage());
    }

    /** @return whether the stage was still to be added to this player */
    public static boolean forget(ServerPlayer player, Identifier stage) {
        return get(player.level().getServer()).forget(player.getUUID(), stage);
    }

    /**
     * At login, once the player and their client know the stages they had. Costs one lookup when nothing waits.
     *
     * @return the stages that are refused for the first time, for the operators
     */
    public static List<Identifier> apply(ServerPlayer player) {
        PendingChanges pending = get(player.level().getServer());
        Map<Identifier, Change> changes = pending.take(player.getUUID());
        List<Identifier> refused = new ArrayList<>();
        boolean anyAdded = false;
        for (Map.Entry<Identifier, Change> change : changes.entrySet()) {
            Identifier stage = change.getKey();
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
                stage, player.getGameProfile().name(), reason(stage)));
        // Their party may have got the rest while they were away.
        giveEarned(player);
        return refused;
    }

    private static void log(ServerPlayer player, Identifier stage, boolean add, boolean changed) {
        Chapters.LOGGER.info("Stage {} {} {}, as a command asked while they were away{}", stage,
                add ? "added to" : "removed from", player.getGameProfile().name(), changed ? "" : ": nothing changed");
    }

    private static String reason(Identifier stage) {
        Set<Identifier> required = StageChanges.requirements(stage);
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

    private Map<UUID, List<Entry>> saved() {
        Map<UUID, List<Entry>> saved = new HashMap<>();
        byPlayer.forEach((player, changes) -> saved.put(player,
                changes.entrySet().stream().map(change -> new Entry(change.getKey(), change.getValue())).toList()));
        return saved;
    }
}
