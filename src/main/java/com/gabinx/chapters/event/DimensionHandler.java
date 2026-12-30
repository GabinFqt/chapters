package com.gabinx.chapters.event;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.logic.DimensionGate;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.LockResolver;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Portal;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;

import java.util.Set;

//? if >=26 {
/*import net.minecraft.world.level.storage.LevelData;
*///?}

/**
 * Blocks travel into locked dimensions and ejects players already inside one.
 */
public final class DimensionHandler {
    private DimensionHandler() {
    }

    public static void onTravel(EntityTravelToDimensionEvent event) {
        Entity entity = event.getEntity();
        if (entity.level().isClientSide()) {
            return;
        }

        ResourceKey<Level> destination = event.getDimension();
        ResourceKey<Level> current = entity.level().dimension();
        if (destination == null || current == null || destination.equals(current)) {
            return;
        }

        if (entity instanceof ServerPlayer player) {
            if (tryBlockPlayerTravel(player, destination)) {
                event.setCanceled(true);
                if (isLeavingTheEnd(player) && !isLocked(player, Level.OVERWORLD)) {
                    sendToOverworld(player);
                }
            }
            return;
        }

        // Vehicle carrying locked players: cancel the whole trip.
        for (Entity passenger : entity.getPassengers()) {
            if (passenger instanceof ServerPlayer player && tryBlockPlayerTravel(player, destination)) {
                event.setCanceled(true);
                return;
            }
        }
    }

    /**
     * The portal under the dragon leads to the bed or respawn anchor of the player, and there is no other way out: with
     * that dimension locked, the player would stand in the portal for ever.
     */
    private static boolean isLeavingTheEnd(ServerPlayer player) {
        return player.level().dimension() == Level.END
                && player.portalProcess != null
                && player.portalProcess.isSamePortal((Portal) Blocks.END_PORTAL);
    }

    private static boolean isLocked(ServerPlayer player, ResourceKey<Level> dimension) {
        //? if <26 {
        return !LockResolver.isFree(player)
                && LockResolver.isDimensionRestricted(player, dimension.location(), Restriction.TRAVEL);
        //?} else {
        /*return !LockResolver.isFree(player)
                && LockResolver.isDimensionRestricted(player, dimension.identifier(), Restriction.TRAVEL);
        *///?}
    }

    private static boolean tryBlockPlayerTravel(ServerPlayer player, ResourceKey<Level> destination) {
        //? if <26 {
        ResourceLocation destId = destination.location();
        //?} else {
        /*ResourceLocation destId = destination.identifier();
        *///?}
        if (!isLocked(player, destination)) {
            return false;
        }
        LockMessages.travel(player, destId);
        return true;
    }

    public static void auditNow(ServerPlayer player) {
        if (player == null || player.level().isClientSide()) {
            return;
        }
        ResourceLocation currentId = player.level().dimension().location();
        boolean currentLocked = isLocked(player, player.level().dimension());
        boolean overworldLocked = isLocked(player, Level.OVERWORLD);
        if (!DimensionGate.shouldEject(currentLocked, overworldLocked)) {
            if (currentLocked && overworldLocked) {
                Chapters.LOGGER.warn(
                        "Player {} is in locked dimension {} and Overworld is also locked; skipping eject",
                        player.getGameProfile().getName(),
                        currentId);
            }
            return;
        }
        if (sendToOverworld(player)) {
            LockMessages.ejected(player, currentId);
        }
    }

    static boolean sendToOverworld(ServerPlayer player) {
        var server = player.level().getServer();
        if (server == null) {
            return false;
        }
        ServerLevel overworld = server.overworld();
        if (overworld == null) {
            return false;
        }
        // The spawn position itself can be inside a block: look for a free place, like a respawn does.
        //? if <26 {
        var pos = player.adjustSpawnLocation(overworld, overworld.getSharedSpawnPos());
        float yaw = overworld.getSharedSpawnAngle();
        return player.teleportTo(
                overworld,
                pos.getX() + 0.5,
                pos.getY(),
                pos.getZ() + 0.5,
                Set.of(),
                yaw,
                0.0F);
        //?} else {
        /*LevelData.RespawnData spawn = server.getWorldData().overworldData().getRespawnData();
        // The spawn position itself can be inside a block: look for a free place, like a respawn does.
        var pos = player.adjustSpawnLocation(overworld, spawn.pos());
        return player.teleportTo(
                overworld,
                pos.getX() + 0.5,
                pos.getY(),
                pos.getZ() + 0.5,
                Set.of(),
                spawn.yaw(),
                spawn.pitch(),
                true);
        *///?}
    }
}
