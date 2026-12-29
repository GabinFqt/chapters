package com.gabinx.chapters.stage;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a broken stage file falls back on when the server starts. */
class KnownStagesTest {
    private static final Identifier STAGE = Identifier.fromNamespaceAndPath("test", "stage");
    private static final Identifier DELETED = Identifier.fromNamespaceAndPath("test", "deleted");
    /** Longer than a string can be in NBT. */
    private static final String LONG_NAME = "é".repeat(40_000);

    @Test
    void aBrokenFileKeepsItsLastDefinitionAcrossARestart() {
        KnownStages known = new KnownStages();
        known.replace(Map.of(STAGE, stage(LONG_NAME), DELETED, stage("deleted")), Set.of());
        known.replace(Map.of(), Set.of(STAGE));

        KnownStages loaded = KnownStages.CODEC.parse(
                NbtOps.INSTANCE, KnownStages.CODEC.encodeStart(NbtOps.INSTANCE, known).getOrThrow()).getOrThrow();
        assertEquals(LONG_NAME, loaded.definition(STAGE).orElseThrow().display().name().getString());
        assertTrue(loaded.definition(DELETED).isEmpty(), "a file that is gone is no broken file");
    }

    @Test
    void theFileIsOnlyWrittenWhenAStageChanges() {
        KnownStages known = new KnownStages();
        known.replace(Map.of(STAGE, stage("a")), Set.of());
        known.setDirty(false);
        known.replace(Map.of(STAGE, stage("a")), Set.of());
        assertFalse(known.isDirty());
        known.replace(Map.of(STAGE, stage("b")), Set.of());
        assertTrue(known.isDirty());
    }

    /** From an older version, or changed by hand. */
    @Test
    void anUnreadableCopyIsLikeNone() {
        CompoundTag stages = new CompoundTag();
        stages.putByteArray(STAGE.toString(), new byte[] {'{'});
        CompoundTag tag = new CompoundTag();
        tag.put("stages", stages);
        assertTrue(KnownStages.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow().definition(STAGE).isEmpty());
    }

    private static JsonObject stage(String name) {
        JsonObject json = JsonParser.parseString("{\"items\": [\"minecraft:stick\"]}").getAsJsonObject();
        json.addProperty("name", name);
        return json;
    }
}
