package com.gabinx.chapters.event;

import com.gabinx.chapters.api.extension.StageEffects;
import com.gabinx.chapters.message.StageNames;
import com.gabinx.chapters.network.StageSync;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** Carries out what the core asks for after a change: client sync, then the inventory, dimension and screen checks. */
public final class StageEffectsHandler implements StageEffects {
    @Override
    public void sendStages(ServerPlayer player) {
        StageSync.sendStages(player);
        ReturnedItems.giveBack(player);
        MerchantTrades.sendAgain(player);
    }

    @Override
    public void sendStageChange(ServerPlayer player, ResourceLocation stage, boolean added) {
        StageSync.sendStageChange(player, stage, added);
        if (added) {
            ReturnedItems.giveBack(player);
            MerchantTrades.sendAgain(player);
        }
    }

    @Override
    public void broadcastLocks() {
        StageSync.broadcastChangedIndices();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            StageNames.sendChanges(server);
        }
        UnenforcedRecipes.recount();
    }

    @Override
    public void enforceLocks(ServerPlayer player) {
        InventoryAuditor.auditAll(player);
        DimensionHandler.auditNow(player);
        ScreenLockHandler.closeIfLocked(player);
        MerchantTrades.sendAgain(player);
    }
}
