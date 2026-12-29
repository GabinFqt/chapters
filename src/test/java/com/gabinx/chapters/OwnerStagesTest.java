package com.gabinx.chapters;

import com.gabinx.chapters.stage.OwnerStages;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static com.gabinx.chapters.TutorialFixtures.TIER_EARLY;
import static com.gabinx.chapters.TutorialFixtures.TIER_MID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class OwnerStagesTest {
    private static final UUID OWNER = UUID.fromString("4f0c1f5e-7f3b-4a57-9d0e-2a4f9d1c7b11");
    private static final UUID VISITOR = UUID.fromString("9a2b6c1d-0e4f-4c3a-8b5d-6e7f8091a2b3");

    @Test
    void survivesARestartAndSkipsPlayersWithoutMachines() {
        OwnerStages stages = new OwnerStages();
        stages.remember(OWNER, Set.of(TIER_EARLY));
        stages.refresh(OWNER, Set.of(TIER_EARLY, TIER_MID));
        stages.refresh(VISITOR, Set.of(TIER_EARLY));

        CompoundTag saved = stages.save(new CompoundTag(), null);
        saved.put("not a player id", saved.get(OWNER.toString()));
        OwnerStages loaded = OwnerStages.load(saved, null);
        assertEquals(Set.of(TIER_EARLY, TIER_MID), loaded.stagesOf(OWNER));
        // Unknown is not "no stage": it must never lock a machine.
        assertNull(loaded.stagesOf(VISITOR));
    }

    /** Only those who placed a machine are kept up to date, so an owner must not leave that list with a damaged entry. */
    @Test
    void damagedEntryIsMendedAtTheNextLogin() {
        CompoundTag saved = new CompoundTag();
        saved.putInt(OWNER.toString(), 7);
        OwnerStages loaded = OwnerStages.load(saved, null);
        assertNull(loaded.stagesOf(OWNER));
        loaded.refresh(VISITOR, Set.of(TIER_EARLY));
        loaded.refresh(OWNER, Set.of(TIER_EARLY));
        assertNull(loaded.stagesOf(VISITOR));
        assertEquals(Set.of(TIER_EARLY), loaded.stagesOf(OWNER));
    }

    /** The world can be saved, and the server started again, before that owner comes back. */
    @Test
    void damagedEntryIsStillMendedAfterARestart() {
        CompoundTag saved = new CompoundTag();
        saved.putInt(OWNER.toString(), 7);
        OwnerStages loaded = OwnerStages.load(saved, null);
        loaded.remember(VISITOR, Set.of(TIER_EARLY));
        OwnerStages again = OwnerStages.load(loaded.save(new CompoundTag(), null), null);
        again.refresh(OWNER, Set.of(TIER_EARLY));
        assertEquals(Set.of(TIER_EARLY), again.stagesOf(OWNER));
        OwnerStages mended = OwnerStages.load(again.save(new CompoundTag(), null), null);
        assertEquals(Set.of(TIER_EARLY), mended.stagesOf(OWNER));
    }
}
