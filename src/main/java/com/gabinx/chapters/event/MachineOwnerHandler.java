package com.gabinx.chapters.event;

import com.gabinx.chapters.ChaptersRegistries;
import com.gabinx.chapters.stage.GenericGate;
import com.gabinx.chapters.stage.MachineOwners;
import com.gabinx.chapters.stage.OwnerStages;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Remembers who placed the machines that {@link com.gabinx.chapters.stage.StationGate} and {@link GenericGate} check. The owner is stored even
 * when nothing is locked yet, so a lock added later applies to it.
 */
public final class MachineOwnerHandler {
    private MachineOwnerHandler() {
    }

    public static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        BlockEntity placed = event.getLevel().getBlockEntity(event.getPos());
        if (placed == null || !MachineOwners.isTracked(placed) && !GenericGate.mayGate(placed)) {
            return;
        }
        // A fake player holds no stages: as an owner it would lock the machine for good.
        if (event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
            MachineOwners.setOwner(placed, player);
        } else {
            MachineOwners.adopt(placed);
        }
    }

    /** Fires on autosave and on logout, right after the player file is written, so both files tell the same story. */
    public static void onPlayerSaved(PlayerEvent.SaveToFile event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            OwnerStages.get(player.server).refresh(
                    player.getUUID(), player.getData(ChaptersRegistries.PLAYER_STAGES).view());
        }
    }
}
