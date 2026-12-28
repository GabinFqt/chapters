package com.gabinx.chapters.event;

import com.gabinx.chapters.ChaptersRegistries;
import com.gabinx.chapters.stage.OwnerStages;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Remembers who placed the machines that {@link com.gabinx.chapters.stage.StationGate} and {@link SlowStations} check. The owner is stored even
 * when nothing is locked yet, so a lock added later applies to it.
 */
public final class MachineOwnerHandler {
    private MachineOwnerHandler() {
    }

    public static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        // A fake player holds no stages: as an owner it would lock the machine for good.
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) {
            return;
        }
        BlockEntity placed = event.getLevel().getBlockEntity(event.getPos());
        if (placed instanceof AbstractFurnaceBlockEntity
                || placed instanceof CrafterBlockEntity
                || placed instanceof BrewingStandBlockEntity) {
            placed.setData(ChaptersRegistries.MACHINE_OWNER, player.getUUID());
            OwnerStages.get(player.server).remember(
                    player.getUUID(), player.getData(ChaptersRegistries.PLAYER_STAGES).view());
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
