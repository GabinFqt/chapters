package com.gabinx.chapters.event;

import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaitingStacksTest {
    /** The stacks lie in chunks that may stay unloaded for weeks: only this file can tell how many there are. */
    @Test
    void theLimitHoldsAfterARestart() {
        UUID owner = UUID.randomUUID();
        CompoundTag saved = new CompoundTag();
        ListTag list = new ListTag();
        for (int i = 0; i < WaitingStacks.MAX_FOR_PLAYER; i++) {
            list.add(new IntArrayTag(UUIDUtil.uuidToIntArray(UUID.randomUUID())));
        }
        saved.put(owner.toString(), list);
        saved.put("nobody", new ListTag());
        // Read as the game does.
        WaitingStacks loaded = WaitingStacks.CODEC.parse(NbtOps.INSTANCE, saved).resultOrPartial().orElseThrow();
        assertFalse(loaded.hasRoom(owner));
        assertTrue(loaded.hasRoom(UUID.randomUUID()));
        CompoundTag again = (CompoundTag) WaitingStacks.CODEC.encodeStart(NbtOps.INSTANCE, loaded).getOrThrow();
        assertEquals(WaitingStacks.MAX_FOR_PLAYER, again.getListOrEmpty(owner.toString()).size());
    }
}
