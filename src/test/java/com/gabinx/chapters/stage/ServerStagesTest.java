package com.gabinx.chapters.stage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

//? if <26 {
import net.minecraft.core.RegistryAccess;
//?} else {
/*import net.minecraft.nbt.NbtOps;
*///?}

class ServerStagesTest {
    /** Everybody would lose the stage with a restart. */
    @Test
    void theWorldKeepsThem() {
        CompoundTag saved = new CompoundTag();
        ListTag stages = new ListTag();
        stages.add(StringTag.valueOf("test:a"));
        stages.add(StringTag.valueOf("test:b"));
        saved.put("stages", stages);
        //? if <26 {
        assertEquals(saved, ServerStages.load(saved, RegistryAccess.EMPTY).save(new CompoundTag(), RegistryAccess.EMPTY));
        //?} else {
        /*ServerStages loaded = ServerStages.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(saved, ServerStages.CODEC.encodeStart(NbtOps.INSTANCE, loaded).getOrThrow());
        *///?}
    }
}
