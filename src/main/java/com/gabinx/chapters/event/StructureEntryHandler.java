package com.gabinx.chapters.event;

import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import com.gabinx.chapters.stage.StructureLocks;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Puts a player who walked into a structure locked with {@code preventEnter} back to where they last stood outside. Once a
 * second for each player, and only while some lock asks for it: the first test is one field.
 */
public final class StructureEntryHandler {
    private static final int EVERY_TICKS = 20;
    /** Not on the tick of the inventory check. */
    private static final int ON_TICK = 10;

    /** By player, server thread only. */
    private static final ServerState.Part<Map<UUID, Place>> LAST_OUTSIDE = ServerState.part(HashMap::new);

    private record Place(ServerLevel level, Vec3 pos, float yaw, float pitch) {
    }

    private StructureEntryHandler() {
    }

    public static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player
                && player.tickCount % EVERY_TICKS == ON_TICK
                && StageManager.get().book().keepsPlayersOut()) {
            check(player);
        }
    }

    public static void check(ServerPlayer player) {
        if (!player.isAlive() || LockResolver.isFree(player)) {
            return;
        }
        ResourceLocation structure = lockedAt(player, player.blockPosition());
        if (structure != null) {
            putBack(player, structure);
        } else if (player.onGround() || player.isInWater() || player.onClimbable()) {
            LAST_OUTSIDE.get().put(player.getUUID(),
                    new Place((ServerLevel) player.level(), player.position(), player.getYRot(), player.getXRot()));
        }
    }

    @Nullable
    private static ResourceLocation lockedAt(ServerPlayer player, BlockPos pos) {
        return StructureLocks.lockedAt(player, pos, Restriction.ENTER);
    }

    private static void putBack(ServerPlayer player, ResourceLocation structure) {
        Place place = LAST_OUTSIDE.get().get(player.getUUID());
        if (place != null && isFree(player, place)) {
            //? if <26 {
            player.teleportTo(
                    place.level, place.pos.x, place.pos.y, place.pos.z, Set.of(), place.yaw, place.pitch);
            //?} else {
            /*player.teleportTo(
                    place.level, place.pos.x, place.pos.y, place.pos.z, Set.of(), place.yaw, place.pitch, true);
            *///?}
        } else if (!sendToSpawn(player)) {
            return;
        }
        player.resetFallDistance();
        LockMessages.entering(player, structure);
    }

    /** They may have stood there with a stage that is gone by now, or something was built there. */
    private static boolean isFree(ServerPlayer player, Place place) {
        return place.level.noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(place.pos))
                && (place.level != (ServerLevel) player.level() || lockedAt(player, BlockPos.containing(place.pos)) == null);
    }

    /** For who was inside before the lock, or since before the server started. With nowhere to go, they stay. */
    private static boolean sendToSpawn(ServerPlayer player) {
        ServerLevel overworld = player.level().getServer().overworld();
        //? if <26 {
        boolean isLocked = StructureLocks.lockedAt(player, overworld, overworld.getSharedSpawnPos(), Restriction.ENTER) != null
                || LockResolver.isDimensionRestricted(player, overworld.dimension().location(), Restriction.TRAVEL);
        //?} else {
        /*boolean isLocked = StructureLocks.lockedAt(player, overworld, overworld.getRespawnData().pos(), Restriction.ENTER) != null
                || LockResolver.isDimensionRestricted(player, overworld.dimension().location(), Restriction.TRAVEL);
        *///?}
        return !isLocked && DimensionHandler.sendToOverworld(player);
    }

    static void forget(ServerPlayer player) {
        LAST_OUTSIDE.get().remove(player.getUUID());
    }
}
