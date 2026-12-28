package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Last saved stages of the players who placed a machine. Their attachment is only loaded while they are online, and
 * their furnaces keep running after they leave. Not used while stages live on FTB teams, which stay loaded.
 */
public final class OwnerStages extends SavedData {
    /** One damaged entry costs that owner alone: the game logs the error and keeps the others. */
    public static final Codec<OwnerStages> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, PlayerStages.CODEC)
            .xmap(OwnerStages::new, saved -> saved.byOwner);
    private static final SavedDataType<OwnerStages> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Chapters.MOD_ID, "owner_stages"), OwnerStages::new, CODEC);

    private final Map<UUID, PlayerStages> byOwner;

    public OwnerStages() {
        this(Map.of());
    }

    private OwnerStages(Map<UUID, PlayerStages> saved) {
        byOwner = new HashMap<>(saved);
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
        if (byOwner.containsKey(owner)) {
            remember(owner, stages);
        }
    }
}
