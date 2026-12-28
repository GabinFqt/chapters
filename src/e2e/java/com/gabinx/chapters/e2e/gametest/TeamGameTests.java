package com.gabinx.chapters.e2e.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.ChaptersRegistries;
import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.compat.ftb.FtbCompat;
import com.gabinx.chapters.stage.PlayerStages;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.network.ClientboundStageDeltaPayload;
import com.gabinx.chapters.network.ClientboundStagesPayload;
import com.gabinx.chapters.stage.StageManager;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.api.event.PlayerLoggedInAfterTeamEvent;
import dev.ftb.mods.ftbteams.api.event.TeamEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * FTB Teams party path. These tests run in their own batch so they do not race the standalone flag.
 * Leaving a party keeps a copy of the stages, then the two sides diverge.
 */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class TeamGameTests {
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void party_sharesUnlockAndAudit(GameTestHelper helper) {
        Party party = party(helper);
        E2eSupport.give(party.b.player(), Items.PRISMARINE_SHARD, 4);
        E2eSupport.settle(party.b.player());
        helper.assertTrue(E2eSupport.count(party.b.player(), Items.PRISMARINE_SHARD) == 0, "B starts locked");
        E2eSupport.grant(party.a.player(), E2eStages.FULL_PRISMARINE);
        helper.assertTrue(ChaptersAPI.hasStage(party.b.player(), E2eStages.FULL_PRISMARINE), "B should share A's stage");
        E2eSupport.give(party.a.player(), Items.PRISMARINE_SHARD, 4);
        E2eSupport.give(party.b.player(), Items.PRISMARINE_SHARD, 4);
        E2eSupport.settle(party.a.player());
        E2eSupport.settle(party.b.player());
        helper.assertTrue(E2eSupport.count(party.b.player(), Items.PRISMARINE_SHARD) >= 4, "B should keep the unlocked item");
        E2eSupport.revoke(party.a.player(), E2eStages.FULL_PRISMARINE);
        helper.assertTrue(E2eSupport.count(party.a.player(), Items.PRISMARINE_SHARD) == 0, "removing the stage should audit A");
        helper.assertTrue(E2eSupport.count(party.b.player(), Items.PRISMARINE_SHARD) == 0, "removing the stage should audit B");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void party_ejectsBothFromEnd(GameTestHelper helper) {
        Party party = party(helper);
        ServerLevel end = party.a.player().server.getLevel(Level.END);
        helper.assertTrue(end != null, "the End level should exist");
        E2eSupport.grant(party.a.player(), E2eStages.END_TRAVEL);
        party.a.player().teleportTo(end, 0.5, 80, 0.5, 0, 0);
        party.b.player().teleportTo(end, 2.5, 80, 0.5, 0, 0);
        helper.assertTrue(party.a.player().level().dimension() == Level.END, "A should reach the End");
        helper.assertTrue(party.b.player().level().dimension() == Level.END, "B should reach the End");
        E2eSupport.revoke(party.a.player(), E2eStages.END_TRAVEL);
        helper.assertTrue(party.a.player().level().dimension() == Level.OVERWORLD, "A should be ejected");
        helper.assertTrue(party.b.player().level().dimension() == Level.OVERWORLD, "B should be ejected");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void party_leaveKeepsCopyThenDiverges(GameTestHelper helper) {
        Party party = party(helper);
        E2eSupport.grant(party.a.player(), E2eStages.FULL_PRISMARINE);
        leave(party.team, party.b.player().getUUID());
        helper.assertTrue(
                ChaptersAPI.hasStage(party.b.player(), E2eStages.FULL_PRISMARINE),
                "leaving should copy the party stages onto the personal team");
        E2eSupport.grant(party.a.player(), E2eStages.TEASE_QUARTZ);
        helper.assertFalse(
                ChaptersAPI.hasStage(party.b.player(), E2eStages.TEASE_QUARTZ),
                "B should stop following the party");
        E2eSupport.revoke(party.b.player(), E2eStages.FULL_PRISMARINE);
        helper.assertTrue(
                ChaptersAPI.hasStage(party.a.player(), E2eStages.FULL_PRISMARINE),
                "B's personal remove should not take the stage from A");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void party_syncsFullPayloadNotDelta(GameTestHelper helper) {
        Party party = party(helper);
        party.a.drainPayloads();
        party.b.drainPayloads();
        E2eSupport.grant(party.a.player(), E2eStages.FULL_PRISMARINE);
        boolean full = false;
        boolean delta = false;
        for (CustomPacketPayload payload : party.b.drainPayloads()) {
            if (payload instanceof ClientboundStagesPayload stages && stages.stages().contains(E2eStages.FULL_PRISMARINE)) {
                full = true;
            }
            if (payload instanceof ClientboundStageDeltaPayload added && added.added() && E2eStages.FULL_PRISMARINE.equals(added.stage())) {
                delta = true;
            }
        }
        helper.assertTrue(full, "B should receive a full stage sync");
        helper.assertFalse(delta, "a party change should not also send a per-player delta");
        helper.succeed();
    }

    /**
     * A stage left in the player attachment must not come back onto the personal team after login.
     */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void legacy_login_remove(GameTestHelper helper) {
        Solo solo = solo(helper);
        ServerPlayer player = solo.player();

        ChaptersAPI.addStage(player, E2eStages.FULL_PRISMARINE);
        ChaptersAPI.addStage(player, E2eStages.PLANKS);
        setPlayerFile(player, E2eStages.FULL_PRISMARINE, E2eStages.PLANKS);

        ChaptersAPI.removeStage(player, E2eStages.FULL_PRISMARINE);
        helper.assertFalse(
                ChaptersAPI.hasStage(player, E2eStages.FULL_PRISMARINE),
                "remove should drop the stage before the next login");
        login(solo.team(), player);
        helper.assertFalse(
                ChaptersAPI.hasStage(player, E2eStages.FULL_PRISMARINE),
                "a removed stage should stay gone after login copies the player file");
        helper.assertTrue(
                ChaptersAPI.hasStage(player, E2eStages.PLANKS),
                "a stage that was kept should still be on the team");
        helper.assertTrue(playerFile(player).isEmpty(), "login should clear the player file after copying it");

        ChaptersAPI.removeStage(player, E2eStages.PLANKS);
        login(solo.team(), player);
        helper.assertFalse(
                ChaptersAPI.hasStage(player, E2eStages.PLANKS),
                "removing the last stage should survive the next login");
        helper.succeed();
    }

    /**
     * A stage only left in the player attachment is dropped by remove, but the player never had it,
     * so remove (and KubeJS {@code stages.remove}) reports nothing removed.
     */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void legacy_remove_reportsTeamOnly(GameTestHelper helper) {
        ServerPlayer player = solo(helper).player();
        setPlayerFile(player, E2eStages.PLANKS);
        helper.assertFalse(
                ChaptersAPI.removeStage(player, E2eStages.PLANKS),
                "a stage only in the player file was not on the team, so nothing was removed");
        helper.assertTrue(playerFile(player).isEmpty(), "remove should still drop the leftover copy");

        ChaptersAPI.addStage(player, E2eStages.FULL_PRISMARINE);
        helper.assertTrue(
                ChaptersAPI.removeStage(player, E2eStages.FULL_PRISMARINE),
                "removing a team stage should report it");
        helper.succeed();
    }

    /**
     * Joining merges the player attachment into the party. A stage the party removes afterwards must not
     * come back from that attachment once the player leaves and logs in on their personal team.
     */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void party_joinClearsPlayerFile(GameTestHelper helper) {
        Party party = party(helper, E2eStages.FULL_PRISMARINE);
        helper.assertTrue(
                ChaptersAPI.hasStage(party.a.player(), E2eStages.FULL_PRISMARINE),
                "joining should merge B's player file into the party");
        helper.assertTrue(playerFile(party.b.player()).isEmpty(), "joining should clear B's player file");

        E2eSupport.revoke(party.a.player(), E2eStages.FULL_PRISMARINE);
        leave(party.team, party.b.player().getUUID());
        Team personal = FTBTeamsAPI.api().getManager().getTeamForPlayer(party.b.player()).orElseThrow();
        helper.assertFalse(personal.isPartyTeam(), "B should be back on a personal team");
        login(personal, party.b.player());
        helper.assertFalse(
                ChaptersAPI.hasStage(party.b.player(), E2eStages.FULL_PRISMARINE),
                "a stage the party removed should stay gone after B leaves and logs in");
        helper.succeed();
    }

    private static void login(Team team, ServerPlayer player) {
        TeamEvent.PLAYER_LOGGED_IN.invoker().accept(new PlayerLoggedInAfterTeamEvent(team, player));
    }

    private static void setPlayerFile(ServerPlayer player, ResourceLocation... stages) {
        player.setData(ChaptersRegistries.PLAYER_STAGES.get(), new PlayerStages(List.of(stages)));
    }

    private static Set<ResourceLocation> playerFile(ServerPlayer player) {
        return player.getData(ChaptersRegistries.PLAYER_STAGES.get()).view();
    }

    private static void teamsReady(GameTestHelper helper) {
        ChaptersConfig.SYNC_WITH_FTB_TEAMS.set(true);
        helper.assertTrue(StageManager.get().get(E2eStages.SOFT_AMETHYST).isPresent(), "e2e stages were not loaded");
        helper.assertTrue(FtbCompat.isTeamsLoaded(), "FTB Teams should be loaded in this run");
        helper.assertTrue(FTBTeamsAPI.api().isManagerLoaded(), "the FTB team manager should be loaded");
    }

    private record Solo(ServerPlayer player, Team team) {
    }

    private static Solo solo(GameTestHelper helper) {
        teamsReady(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        Team team = FTBTeamsAPI.api().getManager().getTeamForPlayer(player).orElseThrow();
        helper.assertFalse(team.isPartyTeam(), "the joined player should be on a personal team");
        return new Solo(player, team);
    }

    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void furnace_followsThePartyOfAnOfflineOwner(GameTestHelper helper) {
        Party party = party(helper);
        BlockPos pos = E2eSupport.placeAs(helper, party.a.player(), Items.FURNACE, new BlockPos(4, 2, 4));
        E2eSupport.logOut(party.a.player());
        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).isEmpty(), "the party has no stage yet");
        E2eSupport.grant(party.b.player(), E2eStages.STATIONS);
        helper.assertTrue(
                E2eSupport.smeltCactus(helper, pos).is(Items.GREEN_DYE),
                "a stage won by B should open the furnace A placed, even while A is away");
        helper.succeed();
    }

    private record Party(E2ePlayers.Joined a, E2ePlayers.Joined b, Team team) {
    }

    /** {@code bPlayerFile} is written after B's login and before B joins, so only the party join sees it. */
    private static Party party(GameTestHelper helper, ResourceLocation... bPlayerFile) {
        teamsReady(helper);
        E2ePlayers.Joined a = E2ePlayers.join(helper);
        E2ePlayers.Joined b = E2ePlayers.join(helper);
        helper.assertTrue(
                FTBTeamsAPI.api().getManager().getTeamForPlayer(a.player()).isPresent(),
                "A should have a personal team after login");
        if (bPlayerFile.length > 0) {
            setPlayerFile(b.player(), bPlayerFile);
        }
        try {
            Team team = FTBTeamsAPI.api().getManager().createPartyTeam(a.player(), "e2e", null, null);
            Method join = team.getClass().getMethod("join", ServerPlayer.class);
            join.invoke(team, b.player());
            helper.assertTrue(team.getMembers().contains(b.player().getUUID()), "B should be in the party");
            return new Party(a, b, team);
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("Could not build the e2e party", e);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException("Could not build the e2e party", e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not build the e2e party", e);
        }
    }

    private static void leave(Team team, UUID playerId) {
        try {
            team.getClass().getMethod("leave", UUID.class).invoke(team, playerId);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException("Could not leave the party", e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not leave the party", e);
        }
    }
}
