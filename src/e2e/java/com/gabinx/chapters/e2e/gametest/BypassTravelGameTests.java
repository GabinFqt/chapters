package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.function.Consumer;

/**
 * A player who wants into the locked End and tries every way in that does not need the stage. A teleport by code is in
 * {@link TravelGameTests}, a stage lost while offline in {@link TeamGameTests}.
 */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class BypassTravelGameTests {
    private static final Vec3 IN_THE_END = new Vec3(0.5, 80, 0.5);

    /** Attempt: walk, or be pushed, into an End portal. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void endPortal_isShut(GameTestHelper helper) {
        attempt(helper, player -> {
            player.setAsInsidePortal((EndPortalBlock) Blocks.END_PORTAL, player.blockPosition());
            player.doTick();
        });
    }

    /** Attempt: {@code /tp} run from inside the End, which is how a command names another dimension. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void commands_doNotEnter(GameTestHelper helper) {
        attempt(helper, player -> player.server.getCommands().performPrefixedCommand(
                player.server.createCommandSourceStack().withSuppressedOutput(),
                "execute in minecraft:the_end run tp " + player.getScoreboardName() + " 0 80 0"));
    }

    /** Attempt: sit in a boat, or on a pig in a boat, that goes through a portal. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void vehicles_doNotCarryThePlayerIn(GameTestHelper helper) {
        attempt(helper, player -> {
            Entity boat = helper.spawn(EntityType.BOAT, new BlockPos(4, 1, 4));
            player.startRiding(boat, true);
            boat.changeDimension(into(player.server.getLevel(Level.END)));
        }, player -> {
            Entity boat = helper.spawn(EntityType.BOAT, new BlockPos(4, 1, 4));
            Entity pig = helper.spawn(EntityType.PIG, new BlockPos(4, 1, 4));
            pig.startRiding(boat, true);
            player.startRiding(pig, true);
            boat.changeDimension(into(player.server.getLevel(Level.END)));
        });
    }

    /** Attempt: throw an ender pearl through the portal and stay outside. It pulls its owner to where it lands. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void enderPearl_doesNotPullThePlayerIn(GameTestHelper helper) {
        attempt(helper, player -> new Pearl(player.server.getLevel(Level.END), player).land());
    }

    /**
     * Attempt: respawn at a bed or an anchor set in the End, after a death and after the credits. A respawn is not a
     * travel for the game: nothing stops it, so the player is sent back.
     */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void respawnPoint_doesNotKeepThePlayerInside(GameTestHelper helper) {
        Consumer<ServerPlayer> sleptInTheEnd =
                player -> player.setRespawnPosition(Level.END, BlockPos.containing(IN_THE_END), 0.0F, true, false);
        attempt(helper, player -> {
            sleptInTheEnd.accept(player);
            player.setHealth(0.0F);
            respawn(player);
        }, player -> {
            sleptInTheEnd.accept(player);
            player.wonGame = true;
            respawn(player);
        });
    }

    /** Runs each attempt without the stage, then with it: an attempt that never reaches the End would prove nothing. */
    @SafeVarargs
    private static void attempt(GameTestHelper helper, Consumer<ServerPlayer>... attempts) {
        E2eSupport.prepare(helper);
        for (int i = 0; i < attempts.length; i++) {
            ServerPlayer locked = E2ePlayers.join(helper, false).player();
            attempts[i].accept(locked);
            helper.assertTrue(whereabouts(locked) == Level.OVERWORLD, "attempt " + i + " should not enter the locked End");
            ServerPlayer unlocked = E2ePlayers.join(helper, false).player();
            E2eSupport.grant(unlocked, E2eStages.END_TRAVEL);
            attempts[i].accept(unlocked);
            helper.assertTrue(whereabouts(unlocked) == Level.END, "attempt " + i + " should enter the End with the stage");
        }
        helper.succeed();
    }

    /** Asks the player list: a respawn replaces the player object. */
    private static ResourceKey<Level> whereabouts(ServerPlayer player) {
        return player.server.getPlayerList().getPlayer(player.getUUID()).level().dimension();
    }

    private static void respawn(ServerPlayer player) {
        player.connection.handleClientCommand(
                new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
    }

    private static DimensionTransition into(ServerLevel end) {
        return new DimensionTransition(end, IN_THE_END, Vec3.ZERO, 0.0F, 0.0F, DimensionTransition.DO_NOTHING);
    }

    private static final class Pearl extends ThrownEnderpearl {
        private Pearl(ServerLevel level, ServerPlayer owner) {
            super(level, owner);
            setPos(IN_THE_END);
        }

        private void land() {
            onHit(BlockHitResult.miss(position(), getDirection(), blockPosition()));
        }
    }
}
