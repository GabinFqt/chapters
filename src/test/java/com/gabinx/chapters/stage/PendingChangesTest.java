package com.gabinx.chapters.stage;

import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PendingChangesTest {
    private static final ResourceLocation FIRST = ResourceLocation.fromNamespaceAndPath("test", "z_first");
    private static final ResourceLocation SECOND = ResourceLocation.fromNamespaceAndPath("test", "a_second");

    /** The player may come back after a restart, and the second stage may require the first one. */
    @Test
    void keepsTheOrderAndTheLastWordAfterARestart() {
        UUID player = UUID.randomUUID();
        PendingChanges pending = new PendingChanges();
        pending.put(player, SECOND, false);
        pending.put(player, FIRST, true);
        pending.put(player, SECOND, true);
        PendingChanges loaded = PendingChanges.load(pending.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        assertEquals(List.of(Map.entry(FIRST, true), Map.entry(SECOND, true)), List.copyOf(loaded.take(player).entrySet()));
        assertEquals(Map.of(), loaded.take(player));
    }
}
