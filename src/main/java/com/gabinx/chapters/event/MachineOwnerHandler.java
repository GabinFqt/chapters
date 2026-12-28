package com.gabinx.chapters.event;

import com.gabinx.chapters.ChaptersRegistries;
import com.gabinx.chapters.stage.MachineOwners;
import com.gabinx.chapters.stage.OwnerStages;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Remembers who placed the machines that {@link com.gabinx.chapters.stage.StationGate} checks. The owner is stored even
 * when nothing is locked yet, so a lock added later applies to it.
 */
public final class MachineOwnerHandler {
    private MachineOwnerHandler() {
    }

    public static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        BlockEntity placed = event.getLevel().getBlockEntity(event.getPos());
        if (placed != null && MachineOwners.isTracked(placed)) {
            MachineOwners.setOwner(placed, player);
        }
    }

    /** Last, so that only a click that nobody refuses counts. */
    public static void onUsed(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || player.isFakePlayer()
                || event.getUseBlock() == TriState.FALSE) {
            return;
        }
        BlockEntity used = event.getLevel().getBlockEntity(event.getPos());
        if (used != null && MachineOwners.isTracked(used)) {
            MachineOwners.onUsedBy(used, player);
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
