package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.logic.StageDefinition;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

//? if <26 {
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
//?} else {
/*import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.saveddata.SavedDataType;
import java.nio.ByteBuffer;
*///?}

/**
 * The stages that the world last read without an error, from files and from scripts. What is broken when the server
 * starts gets its locks from here, because nothing else remembers them then.
 */
final class KnownStages extends SavedData {
    //? if <26 {
    private static final String FILE = "chapters_known_stages";
    private static final String KEY = "stages";
    private static final String SCRIPTS_KEY = "scripts";
    private static final String SCRIPTS_KNOWN_KEY = "scripts_known";
    private static final Factory<KnownStages> FACTORY = new Factory<>(KnownStages::new, KnownStages::load);
    //?} else {
    /*private static final Codec<Map<ResourceLocation, byte[]>> STAGES = Codec.unboundedMap(ResourceLocation.CODEC, Codec.BYTE_BUFFER.xmap(
            KnownStages::bytes, ByteBuffer::wrap));
    static final Codec<KnownStages> CODEC = RecordCodecBuilder.create(known -> known.group(
            STAGES.optionalFieldOf("stages", Map.of()).forGetter(saved -> saved.files),
            STAGES.optionalFieldOf("scripts", Map.of()).forGetter(saved -> saved.scripts),
            Codec.BOOL.optionalFieldOf("scripts_known", false).forGetter(saved -> saved.scriptsKnown))
            .apply(known, KnownStages::new));
    private static final SavedDataType<KnownStages> TYPE = new SavedDataType<>(
            ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "known_stages"), KnownStages::new, CODEC);
    *///?}

    /** Each file as its bytes: a string in NBT ends at 64 KB, and a stage file does not. */
    private final Map<ResourceLocation, byte[]> files = new HashMap<>();
    /** The stages of scripts, as what their files would hold. */
    private final Map<ResourceLocation, byte[]> scripts = new HashMap<>();
    /** Whether the scripts have ever loaded without an error here. Until then nobody knows which stages they define. */
    private boolean scriptsKnown;

    //? if <26 {
    static KnownStages get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE);
    //?} else {
    /*KnownStages() {
    }

    private KnownStages(Map<ResourceLocation, byte[]> files, Map<ResourceLocation, byte[]> scripts, boolean scriptsKnown) {
        this.files.putAll(files);
        this.scripts.putAll(scripts);
        this.scriptsKnown = scriptsKnown;
    }

    private static byte[] bytes(ByteBuffer buffer) {
        byte[] file = new byte[buffer.remaining()];
        buffer.duplicate().get(file);
        return file;
    }

    static KnownStages get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    *///?}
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
        put(files, read);
    }

    /**
     * After each load of the scripts. While one fails, a stage that is missing may be one that it defines, so nothing is
     * forgotten.
     *
     * @param read       every stage that could be read
     * @param unreadable the other ones that the scripts define
     */
    void replaceScripts(Map<ResourceLocation, JsonObject> read, Set<ResourceLocation> unreadable, boolean failed) {
        if (!failed) {
            if (!scriptsKnown) {
                scriptsKnown = true;
                setDirty();
            }
            if (scripts.keySet().removeIf(id -> !read.containsKey(id) && !unreadable.contains(id))) {
                setDirty();
            }
        }
        put(scripts, read);
    }

    void forgetScript(ResourceLocation id) {
        if (scripts.remove(id) != null) {
            setDirty();
        }
    }

    /** Whether {@link #scriptIds} has every stage that the scripts defined when they last worked. */
    boolean scriptsKnown() {
        return scriptsKnown;
    }

    Set<ResourceLocation> scriptIds() {
        return Collections.unmodifiableSet(scripts.keySet());
    }

    private void put(Map<ResourceLocation, byte[]> known, Map<ResourceLocation, JsonObject> read) {
        read.forEach((id, json) -> {
            byte[] now = json.toString().getBytes(StandardCharsets.UTF_8);
            if (!Arrays.equals(now, known.put(id, now))) {
                setDirty();
            }
        });
    }

    Optional<StageDefinition> definition(ResourceLocation id) {
        return read(id, files.get(id));
    }

    Optional<StageDefinition> script(ResourceLocation id) {
        return read(id, scripts.get(id));
    }

    private static Optional<StageDefinition> read(ResourceLocation id, @Nullable byte[] file) {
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

    //? if <26 {
    static KnownStages load(CompoundTag tag, HolderLookup.Provider registries) {
        KnownStages loaded = new KnownStages();
        load(tag.getCompound(KEY), loaded.files);
        load(tag.getCompound(SCRIPTS_KEY), loaded.scripts);
        loaded.scriptsKnown = tag.getBoolean(SCRIPTS_KNOWN_KEY);
        return loaded;
    }

    private static void load(CompoundTag stages, Map<ResourceLocation, byte[]> into) {
        for (String key : stages.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null && stages.contains(key, Tag.TAG_BYTE_ARRAY)) {
                into.put(id, stages.getByteArray(key));
            }
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put(KEY, save(files));
        tag.put(SCRIPTS_KEY, save(scripts));
        tag.putBoolean(SCRIPTS_KNOWN_KEY, scriptsKnown);
        return tag;
    }

    private static CompoundTag save(Map<ResourceLocation, byte[]> known) {
        CompoundTag stages = new CompoundTag();
        known.forEach((id, file) -> stages.putByteArray(id.toString(), file));
        return stages;
    }
    //?}
}
