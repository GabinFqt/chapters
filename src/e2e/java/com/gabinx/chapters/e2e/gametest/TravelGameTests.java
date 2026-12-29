package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.network.ClientboundStageDeltaPayload;
import com.gabinx.chapters.network.ClientboundStageIndicesPayload;
import com.gabinx.chapters.network.ClientboundStagesPayload;
import com.gabinx.chapters.network.StageSync;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.LevelData;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Section 8 plus the server half of respawn, End exit, and {@code /reload}.
 * The respawn check is the 1.4 regression: the stage payload sent for the new player must not be empty.
 */
public class TravelGameTests {
    private static final Identifier PRISMARINE = BuiltInRegistries.ITEM.getKey(Items.PRISMARINE_SHARD);
    private static final Identifier DIAMOND = BuiltInRegistries.ITEM.getKey(Items.DIAMOND);

    public static void endTravel_blockedUntilStage(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        ServerLevel end = player.level().getServer().getLevel(Level.END);
        helper.assertTrue(end != null, "the End level should exist");
        player.teleportTo(end, 0.5, 80, 0.5, Set.of(), 0, 0, false);
        helper.assertTrue(player.level().dimension() == Level.OVERWORLD, "travel into the End should be cancelled");
        E2eSupport.grant(player, E2eStages.END_TRAVEL);
        player.teleportTo(end, 0.5, 80, 0.5, Set.of(), 0, 0, false);
        helper.assertTrue(player.level().dimension() == Level.END, "unlocked travel should reach the End");
        E2eSupport.revoke(player, E2eStages.END_TRAVEL);
        helper.assertTrue(player.level().dimension() == Level.OVERWORLD, "losing the stage should eject back to the Overworld");
        helper.succeed();
    }

    public static void respawn_keepsStagesAndSyncsThem(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined joined = E2ePlayers.join(helper);
        helper.assertTrue(joined.drainedIndicesContainItem(PRISMARINE), "login should send the item index");
        E2eSupport.grant(joined.player(), E2eStages.FULL_PRISMARINE);
        helper.assertTrue(joined.drainedStagesContain(E2eStages.FULL_PRISMARINE), "adding a stage should sync it");
        ServerPlayer respawned = joined.player().level().getServer().getPlayerList().respawn(joined.player(), false, Entity.RemovalReason.KILLED);
        helper.assertTrue(ChaptersAPI.hasStage(respawned, E2eStages.FULL_PRISMARINE), "the new player should still own the stage");
        boolean sawStages = false;
        for (CustomPacketPayload payload : joined.drainPayloads()) {
            if (payload instanceof ClientboundStagesPayload stages) {
                sawStages = true;
                helper.assertTrue(
                        stages.stages().contains(E2eStages.FULL_PRISMARINE),
                        "every stage sync after respawn must include the owned stage, not an empty set");
            }
        }
        helper.assertTrue(sawStages, "respawn should send a stage sync");
        helper.succeed();
    }

    /** Own batch: it moves the world spawn. Players may have built over it since, and an ejection must not bury anybody. */
    public static void ejection_findsAFreePlace(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ServerLevel overworld = helper.getLevel();
        LevelData.RespawnData oldSpawn = overworld.getRespawnData();
        GameRules rules = overworld.getGameRules();
        int oldRadius = rules.get(GameRules.RESPAWN_RADIUS);
        BlockPos buried = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockPos.betweenClosed(buried.offset(-1, -1, -1), buried.offset(1, 2, 1))
                .forEach(pos -> overworld.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        E2eSupport.grant(player, E2eStages.END_TRAVEL);
        player.teleportTo(player.level().getServer().getLevel(Level.END), 0.5, 80, 0.5, Set.of(), 0, 0, false);
        try {
            overworld.setRespawnData(LevelData.RespawnData.of(Level.OVERWORLD, buried, 0.0F, 0.0F));
            rules.set(GameRules.RESPAWN_RADIUS, 0, player.level().getServer());
            E2eSupport.revoke(player, E2eStages.END_TRAVEL);
        } finally {
            overworld.setRespawnData(oldSpawn);
            rules.set(GameRules.RESPAWN_RADIUS, oldRadius, player.level().getServer());
        }
        helper.assertTrue(player.level() == overworld, "the player should be sent out of the End");
        helper.assertTrue(overworld.noCollision(player), "not into a block, landed at " + player.position());
        helper.assertTrue(player.blockPosition().distManhattan(buried) < 8, "and near the spawn, landed at " + player.position());
        helper.succeed();
    }

    /**
     * The portal under the dragon leads to the respawn point. When that is in a locked dimension, the trip is refused and
     * the player would stay in the End, which has no other way out.
     */
    public static void endExit_withALockedRespawnPointLeadsToTheOverworld(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ServerLevel nether = player.level().getServer().getLevel(Level.NETHER);
        BlockPos bed = new BlockPos(0, 100, 0);
        BlockPos.betweenClosed(bed, bed.above(2)).forEach(pos -> nether.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
        player.setRespawnPosition(
                new ServerPlayer.RespawnConfig(LevelData.RespawnData.of(Level.NETHER, bed, 0.0F, 0.0F), true), false);
        ServerLevel end = player.level().getServer().getLevel(Level.END);
        E2eSupport.grant(player, E2eStages.END_TRAVEL);
        player.teleportTo(end, 0.5, 80, 0.5, Set.of(), 0, 0, false);

        player.setAsInsidePortal((Portal) Blocks.END_PORTAL, player.blockPosition());
        TeleportTransition exit = player.portalProcess.getPortalDestination(end, player);
        helper.assertTrue(exit.newLevel() == nether, "the portal should lead to the respawn point");
        player.teleport(exit);
        helper.assertTrue(player.level().dimension() == Level.OVERWORLD,
                "the player should land in the Overworld, is in " + player.level().dimension().identifier());

        E2eSupport.grant(player, E2eStages.NETHER_TRAVEL);
        player.teleportTo(end, 0.5, 80, 0.5, Set.of(), 0, 0, false);
        player.teleport(exit);
        helper.assertTrue(player.level() == nether, "with the stage the portal should lead to the respawn point again");
        E2eSupport.logOut(player);
        helper.succeed();
    }

    /** The lock index is large and stays valid for the whole connection: login sends it, a respawn does not. */
    public static void respawn_keepsTheLockIndexWithoutResendingIt(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined joined = E2ePlayers.join(helper);
        ClientStageView client = new ClientStageView();
        helper.assertTrue(applyToClient(joined, client) == 1, "login should send the lock index once");
        E2eSupport.grant(joined.player(), E2eStages.FULL_PRISMARINE);

        ServerPlayer respawned = joined.player().level().getServer().getPlayerList().respawn(joined.player(), false, Entity.RemovalReason.KILLED);
        helper.assertTrue(applyToClient(joined, client) == 0, "respawn should not send the lock index again");
        helper.assertFalse(client.hidden(null).of(ContentKind.ITEM).contains(PRISMARINE), "the owned item should stay visible after respawn");
        helper.assertTrue(client.hidden(null).of(ContentKind.ITEM).contains(DIAMOND), "a locked item should stay hidden after respawn");
        E2eSupport.revoke(respawned, E2eStages.FULL_PRISMARINE);
        helper.assertTrue(applyToClient(joined, client) == 0, "losing a stage should not send the lock index");
        helper.assertTrue(client.hidden(null).of(ContentKind.ITEM).contains(PRISMARINE), "losing the stage after respawn should hide the item");

        // Definitions rebuilt while the player is dead: the broadcast must reach the old entity's connection.
        respawned.setHealth(0.0F);
        respawned.level().getServer().getPlayerList().getPlayers().forEach(StageSync::sendIndices);
        helper.assertTrue(applyToClient(joined, client) == 1, "a dead player should receive a rebuilt lock index");
        helper.succeed();
    }

    /** Applies the sent payloads the way the client handlers do. Returns how many carried the lock index. */
    private static int applyToClient(E2ePlayers.Joined joined, ClientStageView client) {
        int indexPayloads = 0;
        for (CustomPacketPayload payload : joined.drainPayloads()) {
            if (payload instanceof ClientboundStageIndicesPayload index) {
                indexPayloads++;
                client.replaceIndex(index.index());
            } else if (payload instanceof ClientboundStagesPayload stages) {
                client.setStages(stages.stages());
            } else if (payload instanceof ClientboundStageDeltaPayload delta) {
                if (delta.added()) {
                    client.addStage(delta.stage());
                } else {
                    client.removeStage(delta.stage());
                }
            }
        }
        return indexPayloads;
    }

    /**
     * Without team sync, stages live in the player file. Quitting saves it through {@code PlayerDataStorage}
     * and the next join reads it back, so this checks what lands on disk (not {@code /reload}).
     */
    public static void savedPlayerFile_keepsAddedAndRemovedStages(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ChaptersConfig.SYNC_WITH_FTB_TEAMS.set(false);
        ServerPlayer player = E2ePlayers.join(helper).player();
        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        E2eSupport.grant(player, E2eStages.PLANKS);

        MinecraftServer server = player.level().getServer();
        NameAndId id = new NameAndId(player.getGameProfile());
        server.getPlayerList().getPlayerIo().save(player);
        Set<Identifier> added = stagesInPlayerFile(server, id);
        helper.assertTrue(added.contains(E2eStages.FULL_PRISMARINE),
                "an added stage should still be in the player file");
        helper.assertTrue(added.contains(E2eStages.PLANKS),
                "a second stage should still be in the player file");

        ChaptersAPI.removeStage(player, E2eStages.FULL_PRISMARINE);
        server.getPlayerList().getPlayerIo().save(player);
        Set<Identifier> removed = stagesInPlayerFile(server, id);
        helper.assertFalse(removed.contains(E2eStages.FULL_PRISMARINE),
                "a removed stage should stay out of the player file");
        helper.assertTrue(removed.contains(E2eStages.PLANKS),
                "the stage that was kept should still be in the player file");
        helper.succeed();
    }

    /** The attachment compound the next join deserializes. No second player: a connectionless one gets ticked and crashes. */
    private static Set<Identifier> stagesInPlayerFile(MinecraftServer server, NameAndId id) {
        CompoundTag tag = server.getPlayerList().loadPlayerData(id).orElseThrow(
                () -> new IllegalStateException("player file was not written for " + id));
        ListTag list = tag.getCompoundOrEmpty("neoforge:attachments")
                .getCompoundOrEmpty("chapters:player_stages")
                .getListOrEmpty("stages");
        Set<Identifier> ids = new LinkedHashSet<>();
        for (int i = 0; i < list.size(); i++) {
            Identifier parsed = Identifier.tryParse(list.getString(i).orElse(""));
            if (parsed != null) {
                ids.add(parsed);
            }
        }
        return ids;
    }

    public static void reload_keepsStagesAndLocks(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        var server = player.level().getServer();
        AtomicBoolean finished = new AtomicBoolean();
        server.reloadResources(server.getPackRepository().getSelectedIds()).whenCompleteAsync((ignored, error) -> {
            if (!finished.compareAndSet(false, true)) {
                return;
            }
            try {
            if (error != null) {
                helper.fail("reload failed: " + error.getMessage());
                return;
            }
            helper.assertTrue(
                    StageManagerPresent.prismarine(helper),
                    "prismarine stage should still be loaded after reload");
            helper.assertTrue(ChaptersAPI.hasStage(player, E2eStages.FULL_PRISMARINE), "the player should keep the stage");
            E2eSupport.give(player, Items.QUARTZ, 4);
            E2eSupport.settle(player);
            helper.assertTrue(E2eSupport.count(player, Items.QUARTZ) == 0, "locks should still drop quartz after reload");
            E2eSupport.give(player, Items.PRISMARINE_SHARD, 4);
            E2eSupport.settle(player);
            helper.assertTrue(
                    E2eSupport.count(player, Items.PRISMARINE_SHARD) >= 4,
                    "owned prismarine should stay after reload");
            helper.succeed();
            } catch (Throwable thrown) {
                helper.fail(thrown.toString());
            }
        }, server);
    }

    /** Indirection so the reload callback can mention StageManager without a noisy import in the lambda above. */
    private static final class StageManagerPresent {
        private StageManagerPresent() {
        }

        static boolean prismarine(GameTestHelper helper) {
            return com.gabinx.chapters.stage.StageManager.get().get(E2eStages.FULL_PRISMARINE).isPresent();
        }
    }
}
