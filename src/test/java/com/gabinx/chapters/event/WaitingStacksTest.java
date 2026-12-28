package com.gabinx.chapters.event;

import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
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
            list.add(NbtUtils.createUUID(UUID.randomUUID()));
        }
        saved.put(owner.toString(), list);
        saved.put("nobody", new ListTag());
        WaitingStacks loaded = WaitingStacks.load(saved, RegistryAccess.EMPTY);
        assertFalse(loaded.hasRoom(owner));
        assertTrue(loaded.hasRoom(UUID.randomUUID()));
        assertEquals(WaitingStacks.MAX_FOR_PLAYER,
                loaded.save(new CompoundTag(), RegistryAccess.EMPTY).getList(owner.toString(), 11).size());
    }
}
