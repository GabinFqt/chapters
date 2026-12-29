package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Last saved stages of the players who placed a machine. Their attachment is only loaded while they are online, and
 * their furnaces keep running after they leave. Not used while stages live on FTB teams, which stay loaded.
 */
public final class OwnerStages extends SavedData {
    /** One damaged entry costs that owner alone. The game logs a key that is not a player id, and keeps the others. */
    public static final Codec<OwnerStages> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.PASSTHROUGH)
            .xmap(OwnerStages::read, OwnerStages::saved);
    private static final SavedDataType<OwnerStages> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Chapters.MOD_ID, "owner_stages"), OwnerStages::new, CODEC);

    private final Map<UUID, PlayerStages> byOwner = new HashMap<>();
    /** Owners whose entry could not be read. They get another one at their next login. */
    private final Set<UUID> damaged = new HashSet<>();

    public OwnerStages() {
    }

    private static OwnerStages read(Map<UUID, Dynamic<?>> saved) {
        OwnerStages loaded = new OwnerStages();
        saved.forEach((owner, entry) -> PlayerStages.CODEC.parse(entry)
                .ifSuccess(stages -> loaded.byOwner.put(owner, stages))
                .ifError(error -> {
                    loaded.damaged.add(owner);
                    Chapters.LOGGER.warn("Could not read the stages of {} in {}. Their machines may craft everything"
                            + " until they log in: {}", owner, TYPE.id(), error.message());
                }));
        return loaded;
    }

    private Map<UUID, Dynamic<?>> saved() {
        Map<UUID, Dynamic<?>> saved = new HashMap<>();
        byOwner.forEach((owner, stages) -> saved.put(owner,
                new Dynamic<>(NbtOps.INSTANCE, PlayerStages.CODEC.encodeStart(NbtOps.INSTANCE, stages).getOrThrow())));
        return saved;
    }

    public static OwnerStages get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    /** {@code null} when this player never placed a machine. */
    @Nullable
    public Set<Identifier> stagesOf(UUID owner) {
        PlayerStages stages = byOwner.get(owner);
        return stages == null ? null : stages.view();
    }

    public void remember(UUID owner, Set<Identifier> stages) {
        PlayerStages known = byOwner.get(owner);
        if (known == null || !known.view().equals(stages)) {
            byOwner.put(owner, new PlayerStages(stages));
            setDirty();
            OwnerRevision.next();
        }
    }

    /** Refreshes a player who already placed a machine; others are not worth storing. */
    public void refresh(UUID owner, Set<Identifier> stages) {
        if (byOwner.containsKey(owner) || damaged.remove(owner)) {
            remember(owner, stages);
        }
    }
}
