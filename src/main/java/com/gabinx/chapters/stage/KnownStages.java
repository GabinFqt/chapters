package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.logic.StageDefinition;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The stage files that the world last read without an error. A file that is broken when the server starts gets its locks
 * from here, because nothing else remembers them then.
 */
final class KnownStages extends SavedData {
    private static final String FILE = "chapters_known_stages";
    private static final String KEY = "stages";
    private static final Factory<KnownStages> FACTORY = new Factory<>(KnownStages::new, KnownStages::load);

    /** Each file as its bytes: a string in NBT ends at 64 KB, and a stage file does not. */
    private final Map<ResourceLocation, byte[]> files = new HashMap<>();

    static KnownStages get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE);
    }

    /**
     * After each load. A stage without a file any more is forgotten.
     *
     * @param read   every file without an error
     * @param broken the other ones, which stay as they were here
     */
    void replace(Map<ResourceLocation, JsonObject> read, Set<ResourceLocation> broken) {
        if (files.keySet().removeIf(id -> !read.containsKey(id) && !broken.contains(id))) {
            setDirty();
        }
        update(read);
    }

    /** Written with the world, and only when a file is not the same any more. */
    void update(Map<ResourceLocation, JsonObject> read) {
        read.forEach((id, json) -> {
            byte[] now = json.toString().getBytes(StandardCharsets.UTF_8);
            if (!Arrays.equals(now, files.put(id, now))) {
                setDirty();
            }
        });
    }

    Optional<StageDefinition> definition(ResourceLocation id) {
        byte[] file = files.get(id);
        if (file == null) {
            return Optional.empty();
        }
        try {
            JsonObject json = JsonParser.parseString(new String(file, StandardCharsets.UTF_8)).getAsJsonObject();
            return Optional.of(StageDefinition.fromJson(id, json));
        } catch (RuntimeException e) {
            Chapters.LOGGER.error("Could not read what the world keeps of stage {}", id, e);
            return Optional.empty();
        }
    }

    static KnownStages load(CompoundTag tag, HolderLookup.Provider registries) {
        KnownStages loaded = new KnownStages();
        CompoundTag stages = tag.getCompound(KEY);
        for (String key : stages.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null && stages.contains(key, Tag.TAG_BYTE_ARRAY)) {
                loaded.files.put(id, stages.getByteArray(key));
            }
        }
        return loaded;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag stages = new CompoundTag();
        files.forEach((id, file) -> stages.putByteArray(id.toString(), file));
        tag.put(KEY, stages);
        return tag;
    }
}
