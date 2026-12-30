package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

//? if <26 {
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
//?} else {
/*import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.saveddata.SavedDataType;
*///?}

/**
 * Last saved stages of the players who placed a machine. Their attachment is only loaded while they are online, and
 * their furnaces keep running after they leave. Not used while stages live on FTB teams, which stay loaded.
 */
public final class OwnerStages extends SavedData {
    /** One damaged entry costs that owner alone. The game logs a key that is not a player id, and keeps the others. */
    //? if <26 {
    private static final String FILE = "chapters_owner_stages";
    private static final Factory<OwnerStages> FACTORY = new Factory<>(OwnerStages::new, OwnerStages::load);
    //?} else {
    /*public static final Codec<OwnerStages> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.PASSTHROUGH)
            .xmap(OwnerStages::read, OwnerStages::saved);
    private static final SavedDataType<OwnerStages> TYPE = new SavedDataType<>(
            ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "owner_stages"), OwnerStages::new, CODEC);
    *///?}

    private final Map<UUID, PlayerStages> byOwner = new HashMap<>();
    /**
     * Entries that could not be read, as they were. Their owners get another one at their next login. Until then they are
     * written back, or a restart before that login would forget that these players own a machine.
     */
    //? if <26 {
    private final Map<UUID, Tag> damaged = new HashMap<>();
    //?} else {
    /*private final Map<UUID, Dynamic<?>> damaged = new HashMap<>();

    public OwnerStages() {
    }

    private static OwnerStages read(Map<UUID, Dynamic<?>> saved) {
        OwnerStages loaded = new OwnerStages();
        saved.forEach((owner, entry) -> PlayerStages.CODEC.parse(entry)
                .ifSuccess(stages -> loaded.byOwner.put(owner, stages))
                .ifError(error -> {
                    loaded.damaged.put(owner, entry);
                    Chapters.LOGGER.warn("Could not read the stages of {} in {}. Their machines may craft everything"
                            + " until they log in: {}", owner, TYPE.id(), error.message());
                }));
        return loaded;
    }

    private Map<UUID, Dynamic<?>> saved() {
        Map<UUID, Dynamic<?>> saved = new HashMap<>(damaged);
        byOwner.forEach((owner, stages) -> saved.put(owner,
                new Dynamic<>(NbtOps.INSTANCE, PlayerStages.CODEC.encodeStart(NbtOps.INSTANCE, stages).getOrThrow())));
        return saved;
    }
    *///?}

    public static OwnerStages get(MinecraftServer server) {
        //? if <26 {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE);
        //?} else {
        /*return server.overworld().getDataStorage().computeIfAbsent(TYPE);
        *///?}
    }

    /** {@code null} when this player never placed a machine. */
    @Nullable
    public Set<ResourceLocation> stagesOf(UUID owner) {
        PlayerStages stages = byOwner.get(owner);
        return stages == null ? null : stages.view();
    }

    public void remember(UUID owner, Set<ResourceLocation> stages) {
        damaged.remove(owner);
        PlayerStages known = byOwner.get(owner);
        if (known == null || !known.view().equals(stages)) {
            byOwner.put(owner, new PlayerStages(stages));
            setDirty();
            OwnerRevision.next();
        }
    }

    /** Refreshes a player who already placed a machine; others are not worth storing. */
    public void refresh(UUID owner, Set<ResourceLocation> stages) {
        if (byOwner.containsKey(owner) || damaged.containsKey(owner)) {
            remember(owner, stages);
        }
    }

    //? if <26 {
    public static OwnerStages load(CompoundTag tag, HolderLookup.Provider registries) {
        OwnerStages loaded = new OwnerStages();
        for (String key : tag.getAllKeys()) {
            UUID owner = parseId(key);
            if (owner != null) {
                PlayerStages.CODEC.parse(NbtOps.INSTANCE, tag.get(key))
                        .ifSuccess(stages -> loaded.byOwner.put(owner, stages))
                        .ifError(error -> {
                            loaded.damaged.put(owner, tag.get(key));
                            Chapters.LOGGER.warn("Could not read the stages of {} in {}. Their machines may craft everything"
                                    + " until they log in: {}", owner, FILE, error.message());
                        });
            }
        }
        return loaded;
    }

    /** One damaged entry must cost that owner alone, not every machine of the world. */
    @Nullable
    private static UUID parseId(String key) {
        try {
            return UUID.fromString(key);
        } catch (IllegalArgumentException e) {
            Chapters.LOGGER.warn("Ignored an entry of {} whose key is not a player id: {}", FILE, key);
            return null;
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        damaged.forEach((owner, entry) -> tag.put(owner.toString(), entry));
        byOwner.forEach((owner, stages) ->
                tag.put(owner.toString(), PlayerStages.CODEC.encodeStart(NbtOps.INSTANCE, stages).getOrThrow()));
        return tag;
    }
    //?}
}
