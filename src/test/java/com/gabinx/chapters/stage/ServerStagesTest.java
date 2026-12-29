package com.gabinx.chapters.stage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ServerStagesTest {
    /** Everybody would lose the stage with a restart. */
    @Test
    void theWorldKeepsThem() {
        CompoundTag saved = new CompoundTag();
        ListTag stages = new ListTag();
        stages.add(StringTag.valueOf("test:a"));
        stages.add(StringTag.valueOf("test:b"));
        saved.put("stages", stages);
        ServerStages loaded = ServerStages.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(saved, ServerStages.CODEC.encodeStart(NbtOps.INSTANCE, loaded).getOrThrow());
    }
}
