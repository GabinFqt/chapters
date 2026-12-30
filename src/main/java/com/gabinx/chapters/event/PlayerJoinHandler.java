package com.gabinx.chapters.event;

import com.gabinx.chapters.network.StageSync;
import com.gabinx.chapters.stage.PendingChanges;
import com.gabinx.chapters.stage.StageChanges;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class PlayerJoinHandler {
    private PlayerJoinHandler() {
    }

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            StageChanges.remember(player);
            StageSync.sendLogin(player);
            // Before the dimension check, which would send the player out of where they may stay by now.
            for (ResourceLocation refused : PendingChanges.apply(player)) {
                LoadingProblems.tellOperators(player.level().getServer(), Component.translatable(
                        "chapters.problems.refused", refused.toString(), player.getGameProfile().getName()));
            }
            StageTriggers.onLogin(player);
            DimensionHandler.auditNow(player);
        }
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            StageChanges.forget(player);
            StageSync.forget(player);
            CarriedContainers.forget(player);
            StructureEntryHandler.forget(player);
        }
    }

    /**
     * Sync after the new player entity exists and attachments are copied.
     * Prefer this over {@link PlayerEvent.Clone}: Clone can run before NeoForge's
     * {@code copyOnDeath} listener finishes, which would sync an empty stage set to JEI.
     * <p>
     * Only the stages are sent, a few bytes read from the new entity. The lock index can be hundreds of kilobytes and
     * the client still has it: it belongs to the connection, not to the player entity, and a dead player stays in the
     * player list, so a {@code /reload} during the death screen reaches it through the usual broadcast.
     */
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            StageSync.sendStages(player);
            DimensionHandler.auditNow(player);
            ReturnedItems.giveBack(player);
        }
    }
}
