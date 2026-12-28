package com.gabinx.chapters.event;

import com.gabinx.chapters.network.StageSync;
import com.gabinx.chapters.stage.StageEffects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Carries out what the core asks for after a change: client sync, then the inventory, dimension and screen checks. */
public final class StageEffectsHandler implements StageEffects {
    @Override
    public void sendStages(ServerPlayer player) {
        StageSync.sendStages(player);
    }

    @Override
    public void sendStageChange(ServerPlayer player, ResourceLocation stage, boolean added) {
        StageSync.sendStageChange(player, stage, added);
        if (added) {
            ReturnedItems.giveBack(player);
        }
    }

    @Override
    public void broadcastLocks() {
        StageSync.broadcastChangedIndices();
        UnenforcedRecipes.recount();
    }

    @Override
    public void enforceLocks(ServerPlayer player) {
        InventoryAuditor.auditAll(player);
        DimensionHandler.auditNow(player);
        ScreenLockHandler.closeIfLocked(player);
    }
}
