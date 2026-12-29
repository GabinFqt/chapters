package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.logic.StageDefinition;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.Nullable;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The stages that the world last read without an error, from files and from scripts. What is broken when the server
 * starts gets its locks from here, because nothing else remembers them then.
 */
final class KnownStages extends SavedData {
    private static final Codec<Map<Identifier, byte[]>> STAGES = Codec.unboundedMap(Identifier.CODEC, Codec.BYTE_BUFFER.xmap(
            KnownStages::bytes, ByteBuffer::wrap));
    static final Codec<KnownStages> CODEC = RecordCodecBuilder.create(known -> known.group(
            STAGES.optionalFieldOf("stages", Map.of()).forGetter(saved -> saved.files),
            STAGES.optionalFieldOf("scripts", Map.of()).forGetter(saved -> saved.scripts),
            Codec.BOOL.optionalFieldOf("scripts_known", false).forGetter(saved -> saved.scriptsKnown))
            .apply(known, KnownStages::new));
    private static final SavedDataType<KnownStages> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Chapters.MOD_ID, "known_stages"), KnownStages::new, CODEC);

    /** Each file as its bytes: a string in NBT ends at 64 KB, and a stage file does not. */
    private final Map<Identifier, byte[]> files = new HashMap<>();
    /** The stages of scripts, as what their files would hold. */
    private final Map<Identifier, byte[]> scripts = new HashMap<>();
    /** Whether the scripts have ever loaded without an error here. Until then nobody knows which stages they define. */
    private boolean scriptsKnown;

    KnownStages() {
    }

    private KnownStages(Map<Identifier, byte[]> files, Map<Identifier, byte[]> scripts, boolean scriptsKnown) {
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
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    /**
     * After each load. A stage without a file any more is forgotten.
     *
     * @param read   every file without an error
     * @param broken the other ones, which stay as they were here
     */
    void replace(Map<Identifier, JsonObject> read, Set<Identifier> broken) {
        if (files.keySet().removeIf(id -> !read.containsKey(id) && !broken.contains(id))) {
            setDirty();
        }
        update(read);
    }

    /** Written with the world, and only when a file is not the same any more. */
    void update(Map<Identifier, JsonObject> read) {
        put(files, read);
    }

    /**
     * After each load of the scripts. While one fails, a stage that is missing may be one that it defines, so nothing is
     * forgotten.
     *
     * @param read       every stage that could be read
     * @param unreadable the other ones that the scripts define
     */
    void replaceScripts(Map<Identifier, JsonObject> read, Set<Identifier> unreadable, boolean failed) {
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

    void forgetScript(Identifier id) {
        if (scripts.remove(id) != null) {
            setDirty();
        }
    }

    /** Whether {@link #scriptIds} has every stage that the scripts defined when they last worked. */
    boolean scriptsKnown() {
        return scriptsKnown;
    }

    Set<Identifier> scriptIds() {
        return Collections.unmodifiableSet(scripts.keySet());
    }

    private void put(Map<Identifier, byte[]> known, Map<Identifier, JsonObject> read) {
        read.forEach((id, json) -> {
            byte[] now = json.toString().getBytes(StandardCharsets.UTF_8);
            if (!Arrays.equals(now, known.put(id, now))) {
                setDirty();
            }
        });
    }

    Optional<StageDefinition> definition(Identifier id) {
        return read(id, files.get(id));
    }

    Optional<StageDefinition> script(Identifier id) {
        return read(id, scripts.get(id));
    }

    private static Optional<StageDefinition> read(Identifier id, @Nullable byte[] file) {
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
}
