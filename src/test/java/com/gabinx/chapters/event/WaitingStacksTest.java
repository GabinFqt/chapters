package com.gabinx.chapters.event;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

//? if <26 {
import net.minecraft.core.RegistryAccess;
//?} else {
/*import net.minecraft.nbt.NbtOps;
*///?}

class WaitingStacksTest {
    private static final UUID OWNER = UUID.randomUUID();
    private static final long NOW = 1_000;
    private static final long LATER = NOW + WaitingStacks.FORGOTTEN_AFTER;

    /** The stacks lie in chunks that may stay unloaded for long: only this file can tell how many there are. */
    @Test
    void theLimitHoldsAfterARestart() {
        //? if <26 {
        CompoundTag saved = full().save(new CompoundTag(), RegistryAccess.EMPTY);
        saved.put("nobody", new CompoundTag());
        WaitingStacks loaded = WaitingStacks.load(saved, RegistryAccess.EMPTY);
        //?} else {
        /*CompoundTag saved = save(full());
        saved.put("nobody", new CompoundTag());
        // Read as the game does.
        WaitingStacks loaded = WaitingStacks.CODEC.parse(NbtOps.INSTANCE, saved).resultOrPartial().orElseThrow();
        *///?}
        assertFalse(loaded.hasRoom(OWNER, LATER - 1, stack -> false));
        assertTrue(loaded.hasRoom(UUID.randomUUID(), NOW, stack -> false));
        //? if <26 {
        assertEquals(WaitingStacks.MAX_FOR_PLAYER,
                loaded.save(new CompoundTag(), RegistryAccess.EMPTY).getCompound(OWNER.toString()).size());
        //?} else {
        /*assertEquals(WaitingStacks.MAX_FOR_PLAYER, save(loaded).getCompoundOrEmpty(OWNER.toString()).size());
        *///?}
    }

    @Test
    void stacksThatAreLostMakeRoomAfterADay() {
        assertTrue(full().hasRoom(OWNER, LATER, stack -> false));

        WaitingStacks loaded = full();
        assertFalse(loaded.hasRoom(OWNER, LATER, stack -> true), "those in loaded chunks still wait");
        assertFalse(loaded.hasRoom(OWNER, LATER + 1, stack -> false), "and were seen just now");
    }

    /** Somebody has put an older level.dat back. */
    @Test
    void aClockThatGoesBackDelaysThatOnce() {
        WaitingStacks waiting = full();
        assertFalse(waiting.hasRoom(OWNER, 0, stack -> false));
        assertTrue(waiting.hasRoom(OWNER, WaitingStacks.FORGOTTEN_AFTER, stack -> false));
    }

    //? if >=26 {
    /*private static CompoundTag save(WaitingStacks waiting) {
        return (CompoundTag) WaitingStacks.CODEC.encodeStart(NbtOps.INSTANCE, waiting).getOrThrow();
    }

    *///?}
    private static WaitingStacks full() {
        WaitingStacks waiting = new WaitingStacks();
        for (int i = 0; i < WaitingStacks.MAX_FOR_PLAYER; i++) {
            waiting.add(OWNER, UUID.randomUUID(), NOW);
        }
        return waiting;
    }
}
