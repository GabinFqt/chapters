package com.gabinx.chapters.stage;

import com.gabinx.chapters.stage.PendingChanges.Change;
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
    private static final UUID EARLY = UUID.randomUUID();

    /** The player may come back after a restart, and the second stage may require the first one. */
    @Test
    void keepsTheOrderAndTheLastWordAfterARestart() {
        UUID player = UUID.randomUUID();
        PendingChanges pending = new PendingChanges();
        pending.put(player, SECOND, Change.REMOVE);
        pending.put(player, FIRST, Change.ADD_REFUSED);
        pending.put(player, SECOND, Change.ADD);
        pending.put(EARLY, FIRST, Change.ADD_EARNED);
        PendingChanges loaded = PendingChanges.load(pending.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        assertEquals(List.of(Map.entry(FIRST, Change.ADD_REFUSED), Map.entry(SECOND, Change.ADD)), List.copyOf(loaded.take(player).entrySet()));
        assertEquals(Map.of(), loaded.take(player));
        assertEquals(Map.of(FIRST, Change.ADD_EARNED), loaded.take(EARLY));
    }
}
