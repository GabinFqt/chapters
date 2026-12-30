package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.ChaptersRegistries;
import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.api.TeamStageResult;
import com.gabinx.chapters.api.event.OfflineStageAddingEvent;
import com.gabinx.chapters.compat.ftb.FtbCompat;
import com.gabinx.chapters.e2e.E2eExtension;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.e2e.StageEventLog;
import com.gabinx.chapters.event.LoadingProblems;
import com.gabinx.chapters.network.ClientboundStageDeltaPayload;
import com.gabinx.chapters.network.ClientboundStagesPayload;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.OwnerRevision;
import com.gabinx.chapters.stage.PlayerStages;
import com.gabinx.chapters.stage.StageChanges;
import com.gabinx.chapters.stage.StageManager;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.reward.StageReward;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.api.TeamStagesHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundMerchantOffersPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static com.gabinx.chapters.e2e.StageEventLog.line;

//? if <26 {
import dev.ftb.mods.ftbteams.api.event.PlayerLoggedInAfterTeamEvent;
import dev.ftb.mods.ftbteams.api.event.TeamEvent;
//?} else {
/*import dev.ftb.mods.ftbteams.api.event.TeamPlayerLoggedInEvent;
import dev.ftb.mods.ftbteams.api.neoforge.FTBTeamsEvent;
import net.minecraft.world.entity.Relative;
*///?}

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

    /**
     * As with an FTB Teams that Chapters does not support: the stages stay on the team, where nobody can read them. That
     * is no reason to take anything from the players.
     */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void teamsThatCannotBeRead_costNobodyAnItem(GameTestHelper helper) {
        Party party = party(helper);
        ServerPlayer player = party.b.player();
        E2eSupport.grant(party.a.player(), E2eStages.FULL_PRISMARINE);
        E2eSupport.give(player, Items.PRISMARINE_SHARD, 4);
        E2eSupport.settle(player);
        helper.assertTrue(E2eSupport.count(player, Items.PRISMARINE_SHARD) == 4, "the stage of the team should count");
        setTeamsActive(false);
        try {
            helper.assertFalse(ChaptersAPI.hasStage(player, E2eStages.FULL_PRISMARINE), "the stage should be out of reach");
            E2eSupport.settle(player);
            helper.assertTrue(E2eSupport.count(player, Items.PRISMARINE_SHARD) == 4, "nothing should be thrown out");
            helper.assertTrue(LoadingProblems.notConnected().getFirst().startsWith("FTB Teams"), "operators should be told");
            ChaptersConfig.SYNC_WITH_FTB_TEAMS.set(false);
            E2eSupport.settle(player);
            helper.assertTrue(E2eSupport.count(player, Items.PRISMARINE_SHARD) == 0, "a player's own stages can always be read");
        } finally {
            ChaptersConfig.SYNC_WITH_FTB_TEAMS.set(true);
            setTeamsActive(true);
        }
        helper.assertTrue(ChaptersAPI.hasStage(player, E2eStages.FULL_PRISMARINE), "the team should still have its stage");
        helper.succeed();
    }

    /** What a refused connection leaves behind: see {@link FtbCompat#bootstrap}. */
    private static void setTeamsActive(boolean active) {
        try {
            Field field = FtbCompat.class.getDeclaredField("teamsActive");
            field.setAccessible(true);
            field.setBoolean(null, active);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void party_ejectsBothFromEnd(GameTestHelper helper) {
        Party party = party(helper);
        //? if <26 {
        ServerLevel end = party.a.player().server.getLevel(Level.END);
        //?} else {
        /*ServerLevel end = party.a.player().level().getServer().getLevel(Level.END);
        *///?}
        helper.assertTrue(end != null, "the End level should exist");
        E2eSupport.grant(party.a.player(), E2eStages.END_TRAVEL);
        //? if <26 {
        party.a.player().teleportTo(end, 0.5, 80, 0.5, 0, 0);
        party.b.player().teleportTo(end, 2.5, 80, 0.5, 0, 0);
        //?} else {
        /*party.a.player().teleportTo(end, 0.5, 80, 0.5, Set.<Relative>of(), 0, 0, false);
        party.b.player().teleportTo(end, 2.5, 80, 0.5, Set.<Relative>of(), 0, 0, false);
        *///?}
        helper.assertTrue(party.a.player().level().dimension() == Level.END, "A should reach the End");
        helper.assertTrue(party.b.player().level().dimension() == Level.END, "B should reach the End");
        E2eSupport.revoke(party.a.player(), E2eStages.END_TRAVEL);
        helper.assertTrue(party.a.player().level().dimension() == Level.OVERWORLD, "A should be ejected");
        helper.assertTrue(party.b.player().level().dimension() == Level.OVERWORLD, "B should be ejected");
        helper.succeed();
    }

    /** With {@code keepPartyStagesOnLeave = true}. */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void party_leaveKeepsCopyThenDiverges(GameTestHelper helper) {
        Party party = party(helper);
        E2eSupport.grant(party.a.player(), E2eStages.FULL_PRISMARINE);
        ChaptersConfig.KEEP_PARTY_STAGES_ON_LEAVE.set(true);
        try {
            leave(party.team, party.b.player().getUUID());
        } finally {
            ChaptersConfig.KEEP_PARTY_STAGES_ON_LEAVE.set(false);
        }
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

    /** The default, {@code keepPartyStagesOnLeave = false}: what B brought in and what B earned, not what A earned. */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void party_leaveKeepsOwnStagesOnly(GameTestHelper helper) {
        teamsReady(helper);
        ServerPlayer a = E2ePlayers.join(helper).player();
        ServerPlayer b = E2ePlayers.join(helper).player();
        E2eSupport.grant(b, E2eStages.PLANKS);
        E2eSupport.grant(b, E2eStages.OR_A);
        setPlayerFile(b, E2eStages.OR_B);
        Team team = createParty(a);
        join(helper, team, b);
        E2eSupport.grant(a, E2eStages.FULL_PRISMARINE);
        E2eSupport.grant(a, E2eStages.TEASE_QUARTZ);
        // The party has it already: B claims the same Stage Reward second.
        E2eSupport.grant(b, E2eStages.TEASE_QUARTZ);
        E2eSupport.grant(b, E2eStages.USE);
        E2eSupport.revoke(a, E2eStages.OR_A);

        leave(team, b.getUUID());
        helper.assertValueEqual(
                ChaptersAPI.getStages(b),
                Set.of(E2eStages.PLANKS, E2eStages.OR_B, E2eStages.TEASE_QUARTZ, E2eStages.USE),
                "stages of B after leaving");
        helper.assertTrue(
                ChaptersAPI.hasStage(a, E2eStages.FULL_PRISMARINE) && ChaptersAPI.hasStage(a, E2eStages.USE),
                "the party should keep everything it was given");
        helper.succeed();
    }

    /** An advanced player who joins and leaves again must not open everything for the party. */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void party_losesWhatAVisitorBrought(GameTestHelper helper) {
        teamsReady(helper);
        ServerPlayer a = E2ePlayers.join(helper).player();
        ServerPlayer b = E2ePlayers.join(helper).player();
        ServerPlayer c = E2ePlayers.join(helper).player();
        E2eSupport.grant(a, E2eStages.OR_A);
        for (ResourceLocation stage : List.of(
                E2eStages.PLANKS, E2eStages.TEASE_QUARTZ, E2eStages.RULES_FIRST, E2eStages.USE, E2eStages.OR_A)) {
            E2eSupport.grant(b, stage);
        }
        E2eSupport.grant(c, E2eStages.USE);
        Team team = createParty(a);
        join(helper, team, b);
        join(helper, team, c);
        helper.assertTrue(ChaptersAPI.hasStage(a, E2eStages.PLANKS), "the party should have the stages of a visitor while they are there");
        // The party earns one that B brought, and one that needs another one of B.
        E2eSupport.grant(a, E2eStages.TEASE_QUARTZ);
        E2eSupport.grant(a, E2eStages.RULES);

        leave(team, b.getUUID());
        helper.assertValueEqual(ChaptersAPI.getStages(a),
                Set.of(E2eStages.OR_A, E2eStages.TEASE_QUARTZ, E2eStages.RULES, E2eStages.RULES_FIRST, E2eStages.USE),
                "stages of the party after B left");
        helper.assertValueEqual(ChaptersAPI.getStages(b),
                Set.of(E2eStages.PLANKS, E2eStages.TEASE_QUARTZ, E2eStages.RULES_FIRST, E2eStages.USE, E2eStages.OR_A),
                "stages of B, who leaves as they came");
        leave(team, c.getUUID());
        helper.assertFalse(ChaptersAPI.hasStage(a, E2eStages.USE), "the last one who brought it has left");
        helper.succeed();
    }

    /** B lost the first stage, which leaves the second one alone. The party must not get it without the first one. */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void party_requiresHoldForAVisitor(GameTestHelper helper) {
        teamsReady(helper);
        ServerPlayer a = E2ePlayers.join(helper).player();
        ServerPlayer b = E2ePlayers.join(helper).player();
        E2eSupport.grant(b, E2eStages.RULES_FIRST);
        E2eSupport.grant(b, E2eStages.RULES);
        E2eSupport.revoke(b, E2eStages.RULES_FIRST);
        Team team = createParty(a);
        join(helper, team, b);
        helper.assertFalse(ChaptersAPI.hasStage(a, E2eStages.RULES), "the party lacks what this stage requires");
        leave(team, b.getUUID());
        helper.assertTrue(ChaptersAPI.hasStage(b, E2eStages.RULES), "B should get it back when they leave");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void command_reachesThePartyOfAPlayerWhoIsAway(GameTestHelper helper) {
        Party party = party(helper);
        ServerPlayer a = party.a.player();
        UUID away = party.b.player().getUUID();
        E2eSupport.logOut(party.b.player());
        helper.assertTrue(OfflinePlayerGameTests.run(helper, "add " + away + " " + E2eStages.PLANKS) == 1
                && ChaptersAPI.hasStage(a, E2eStages.PLANKS), "the party should have the stage at once");
        helper.assertTrue(OfflinePlayerGameTests.run(helper, "add " + away + " " + E2eStages.RULES) == 0,
                "a stage that requires another one should be refused");
        helper.assertTrue(OfflinePlayerGameTests.run(helper, "remove " + away + " " + E2eStages.PLANKS) == 1
                && !ChaptersAPI.hasStage(a, E2eStages.PLANKS), "and lose it at once");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void party_syncsOneStageByItsId(GameTestHelper helper) {
        Party party = party(helper);
        party.a.drainPayloads();
        party.b.drainPayloads();
        E2eSupport.grant(party.a.player(), E2eStages.FULL_PRISMARINE);
        E2eSupport.revoke(party.a.player(), E2eStages.FULL_PRISMARINE);
        List<CustomPacketPayload> sent = party.b.drainPayloads().stream().filter(payload ->
                payload instanceof ClientboundStagesPayload || payload instanceof ClientboundStageDeltaPayload).toList();
        helper.assertTrue(sent.equals(List.of(
                        new ClientboundStageDeltaPayload(E2eStages.FULL_PRISMARINE, true),
                        new ClientboundStageDeltaPayload(E2eStages.FULL_PRISMARINE, false))),
                "B should get the one stage each time, got " + sent);
        helper.succeed();
    }

    /**
     * Whoever loses a stage has their locks applied at once, however they lose it, and nobody else. The items go before
     * the check of the next second.
     */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void party_auditsWhoLosesAStage(GameTestHelper helper) {
        teamsReady(helper);
        ServerPlayer a = E2ePlayers.join(helper).player();
        ServerPlayer b = E2ePlayers.join(helper).player();
        // B keeps the second stage without the one it requires: a party holds it back.
        for (ResourceLocation stage : List.of(E2eStages.RULES_FIRST, E2eStages.RULES, E2eStages.TEASE_QUARTZ)) {
            E2eSupport.grant(b, stage);
        }
        E2eSupport.revoke(b, E2eStages.RULES_FIRST);
        ItemStack strength = PotionContents.createItemStack(Items.POTION, Potions.STRENGTH);
        b.getInventory().add(strength.copy());
        Team team = createParty(a);
        int ofA = E2eExtension.timesEnforced(a);
        join(helper, team, b);
        helper.assertTrue(E2eSupport.count(b, Items.POTION) == 0, "the party holds the stage of the potion back");
        helper.assertTrue(E2eExtension.timesEnforced(a) == ofA, "A has only gained what B brought");

        int ofB = E2eExtension.timesEnforced(b);
        E2eSupport.grant(a, E2eStages.FULL_PRISMARINE);
        //? if <26 {
        ChaptersAPI.addTeamStage(a.server, team.getId(), E2eStages.PLANKS);
        //?} else {
        /*ChaptersAPI.addTeamStage(a.level().getServer(), team.getId(), E2eStages.PLANKS);
        *///?}
        TeamStagesHelper.addTeamStages(team, List.of(E2eStages.OR_A.toString(), E2eStages.OR_B.toString()));
        helper.assertTrue(ChaptersAPI.hasStage(b, E2eStages.OR_B), "the party should have all of them");
        helper.assertTrue(E2eExtension.timesEnforced(a) == ofA && E2eExtension.timesEnforced(b) == ofB,
                "a stage that is gained should apply no lock again");

        E2eSupport.give(b, Items.PRISMARINE_SHARD, 4);
        E2eSupport.give(a, Items.QUARTZ, 4);
        leave(team, b.getUUID());
        helper.assertTrue(E2eSupport.count(b, Items.PRISMARINE_SHARD) == 0, "B leaves without what A earned");
        helper.assertTrue(E2eExtension.timesEnforced(a) == ofA + 1, "the party loses what B had brought");
        helper.succeed();
    }

    /** What a lock had thrown out and nobody could pick up comes back with a stage that a team mate earns. */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void party_gainBringsStacksBack(GameTestHelper helper) {
        Party party = party(helper);
        ServerPlayer b = party.b.player();
        for (List<ResourceLocation> gained : List.of(
                List.of(E2eStages.FULL_PRISMARINE), List.of(E2eStages.FULL_PRISMARINE, E2eStages.PLANKS))) {
            E2eSupport.give(b, Items.PRISMARINE_SHARD, 3);
            E2eSupport.settle(b);
            ItemEntity dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, b.getBoundingBox().inflate(3),
                    entity -> entity.getItem().is(Items.PRISMARINE_SHARD) && b.getUUID().equals(entity.getTarget())).getFirst();
            dropped.setPos(dropped.getX(), helper.getLevel().getMinBuildHeight() - 100, dropped.getZ());
            dropped.tick();
            TeamStagesHelper.addTeamStages(party.team, gained.stream().map(ResourceLocation::toString).toList());
            helper.assertTrue(E2eSupport.count(b, Items.PRISMARINE_SHARD) == 3, "the stack should come back with " + gained);
            b.getInventory().clearContent();
            E2eSupport.revoke(b, E2eStages.FULL_PRISMARINE);
        }
        helper.succeed();
    }

    /** Somebody trades while the party gets two stages at once: their screen has to change with the first one of them. */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void party_severalStagesAtOnce_refreshTheTrades(GameTestHelper helper) {
        Party party = party(helper);
        ServerPlayer b = party.b.player();
        b.setGameMode(GameType.SURVIVAL);
        AbstractVillager trader = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(3, 1, 3));
        trader.getOffers().clear();
        trader.getOffers().add(new MerchantOffer(new ItemCost(Items.EMERALD), new ItemStack(Items.PHANTOM_MEMBRANE), 9, 1, 0));
        trader.getOffers().add(new MerchantOffer(new ItemCost(Items.EMERALD), new ItemStack(Items.STICK), 9, 1, 0));
        //? if <26 {
        b.interactOn(trader, InteractionHand.MAIN_HAND);
        //?} else {
        /*b.interactOn(trader, InteractionHand.MAIN_HAND, trader.position());
        *///?}
        helper.assertValueEqual(offersSent(party.b), 1, "offers without the stage");
        TeamStagesHelper.addTeamStages(party.team, List.of(E2eStages.TRADES.toString(), E2eStages.PLANKS.toString()));
        helper.assertValueEqual(offersSent(party.b), 2, "offers once the stages have come");
        b.closeContainer();
        trader.discard();
        helper.succeed();
    }

    /** How long the last list of offers was that went to the client, or -1 when none went. */
    private static int offersSent(E2ePlayers.Joined joined) {
        joined.channel().runPendingTasks();
        int last = -1;
        Object message;
        while ((message = joined.channel().readOutbound()) != null) {
            if (message instanceof ClientboundMerchantOffersPacket packet) {
                last = packet.getOffers().size();
            }
        }
        return last;
    }

    /** A real quest of FTB Quests, which claims its Stage Reward by itself once it is completed. */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void questReward_givesTheStage(GameTestHelper helper) {
        Solo solo = solo(helper);
        ServerPlayer player = solo.player();
        //? if <26 {
        ServerQuestFile file = ServerQuestFile.INSTANCE;
        //?} else {
        /*ServerQuestFile file = ServerQuestFile.getInstance();
        *///?}
        Chapter chapter = new Chapter(file.newID(), file, file.getDefaultChapterGroup());
        Quest quest = new Quest(file.newID(), chapter);
        quest.addReward(new StageReward(file.newID(), quest, E2eStages.PLANKS.toString()));
        TeamData progress = file.getOrCreateTeamData(solo.team());
        progress.checkAutoCompletion(quest);
        helper.assertFalse(ChaptersAPI.hasStage(player, E2eStages.PLANKS), "the quest is not done yet");
        progress.setCompleted(quest.id, new Date());
        progress.checkAutoCompletion(quest);
        helper.assertTrue(ChaptersAPI.hasStage(player, E2eStages.PLANKS), "the reward should give the stage");
        helper.succeed();
    }

    /**
     * A stage left in the player attachment must not come back onto the personal team after login.
     */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void legacy_login_remove(GameTestHelper helper) {
        Solo solo = solo(helper);
        ServerPlayer player = solo.player();

        setPlayerFile(player, E2eStages.OR_A);
        try (StageEventLog log = new StageEventLog(player)) {
            login(solo.team(), player);
            helper.assertTrue(ChaptersAPI.hasStage(player, E2eStages.OR_A), "login should move the player file to the team");
            expect(helper, log);
        }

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

    /**
     * One event per online member who really gained the stage, one request event for the party, and none for the
     * moves around a join or a leave that leave a player with the same stages. Who leaves loses what the others earned.
     */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void party_eventsPerMember(GameTestHelper helper) {
        teamsReady(helper);
        ServerPlayer a = E2ePlayers.join(helper).player();
        ServerPlayer b = E2ePlayers.join(helper).player();
        ChaptersAPI.addStage(a, E2eStages.PLANKS);
        ChaptersAPI.addStage(b, E2eStages.TEASE_QUARTZ);
        try (StageEventLog log = new StageEventLog(a, b)) {
            Team team = createParty(a);
            expect(helper, log);
            join(helper, team, b);
            expect(helper, log,
                    line("added", a, E2eStages.TEASE_QUARTZ, true), line("added", b, E2eStages.PLANKS, true));

            ChaptersAPI.addStage(a, E2eStages.FULL_PRISMARINE);
            expect(helper, log,
                    line("adding", a, E2eStages.FULL_PRISMARINE, true),
                    line("added", a, E2eStages.FULL_PRISMARINE, true),
                    line("added", b, E2eStages.FULL_PRISMARINE, true));

            leave(team, b.getUUID());
            expect(helper, log,
                    line("removed", a, E2eStages.TEASE_QUARTZ, true),
                    line("removed", b, E2eStages.FULL_PRISMARINE, false), line("removed", b, E2eStages.PLANKS, false));
            ChaptersAPI.removeStage(b, E2eStages.TEASE_QUARTZ);
            expect(helper, log,
                    line("removing", b, E2eStages.TEASE_QUARTZ, false), line("removed", b, E2eStages.TEASE_QUARTZ, false));
        }
        helper.succeed();
    }

    /** FTB Teams switches the team before the stages have moved; an audit in between would drop unlocked items. */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void party_joinAndLeaveKeepUnlockedItems(GameTestHelper helper) {
        teamsReady(helper);
        ServerPlayer a = E2ePlayers.join(helper).player();
        ServerPlayer b = E2ePlayers.join(helper).player();
        ChaptersAPI.addStage(b, E2eStages.FULL_PRISMARINE);
        E2eSupport.give(b, Items.PRISMARINE_SHARD, 4);
        Team team = createParty(a);
        join(helper, team, b);
        helper.assertTrue(E2eSupport.count(b, Items.PRISMARINE_SHARD) == 4, "joining a party should drop nothing");
        leave(team, b.getUUID());
        helper.assertTrue(E2eSupport.count(b, Items.PRISMARINE_SHARD) == 4, "leaving a party should drop nothing");
        helper.succeed();
    }

    /** What an FTB Quests stage reward set as a team reward calls. It writes into a set all teams share by default. */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void team_stageFromFtbHelper(GameTestHelper helper) {
        Solo solo = solo(helper);
        ServerPlayer other = solo(helper).player();
        ServerPlayer player = solo.player();
        try (StageEventLog log = new StageEventLog(player, other)) {
            TeamStagesHelper.addTeamStage(solo.team(), E2eStages.PLANKS.toString());
            helper.assertTrue(ChaptersAPI.hasStage(player, E2eStages.PLANKS), "the team should have its first stage");
            helper.assertFalse(ChaptersAPI.hasStage(other, E2eStages.PLANKS), "another team should not get it");
            TeamStagesHelper.addTeamStage(solo.team(), E2eStages.TEASE_QUARTZ.toString());
            TeamStagesHelper.removeTeamStage(solo.team(), E2eStages.PLANKS.toString());
            expect(helper, log,
                    line("added", player, E2eStages.PLANKS, false),
                    line("added", player, E2eStages.TEASE_QUARTZ, false),
                    line("adding", player, E2eStages.PLANKS, false),
                    line("adding", player, E2eStages.TEASE_QUARTZ, false),
                    line("removed", player, E2eStages.PLANKS, false));
        }
        helper.succeed();
    }

    /** A team reward of FTB Quests writes to the team itself. A stage that the party already had is not a new one. */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void team_writeFollowsRequires(GameTestHelper helper) {
        Solo solo = solo(helper);
        ServerPlayer player = solo.player();
        MinecraftServer server = helper.getLevel().getServer();
        try (StageEventLog log = new StageEventLog(player)) {
            TeamStagesHelper.addTeamStage(solo.team(), E2eStages.RULES.toString());
            helper.assertFalse(
                    TeamStagesHelper.hasTeamStage(solo.team(), E2eStages.RULES.toString()), "the early stage should be taken out");
            helper.assertTrue(
                    ChaptersAPI.addTeamStage(server, solo.team().getId(), E2eStages.RULES) == TeamStageResult.UNAVAILABLE,
                    "the API should refuse it too");
            expect(helper, log);
            TeamStagesHelper.addTeamStages(
                    solo.team(), List.of(E2eStages.RULES.toString(), E2eStages.RULES_FIRST.toString()));
            helper.assertTrue(ChaptersAPI.hasStage(player, E2eStages.RULES), "both together should be accepted");
        }

        TeamStagesHelper.removeTeamStage(solo.team(), E2eStages.RULES_FIRST.toString());
        TeamStagesHelper.addTeamStage(solo.team(), E2eStages.PLANKS.toString());
        helper.assertTrue(ChaptersAPI.hasStage(player, E2eStages.RULES), "a later write should leave what was there");
        helper.succeed();
    }

    /** A listener that refuses a stage is asked whatever gives it: the API with the id of a team, or another mod. */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void team_grantCanBeRefused(GameTestHelper helper) {
        Party party = party(helper);
        ServerPlayer a = party.a.player();
        MinecraftServer server = helper.getLevel().getServer();
        try (StageEventLog log = new StageEventLog(a)) {
            log.refuse = true;
            helper.assertTrue(ChaptersAPI.addTeamStage(server, party.team.getId(), E2eStages.PLANKS) == TeamStageResult.UNAVAILABLE,
                    "the API should not give a stage that a listener refuses");
            TeamStagesHelper.addTeamStage(party.team, E2eStages.PLANKS.toString());
            helper.assertFalse(TeamStagesHelper.hasTeamStage(party.team, E2eStages.PLANKS.toString()),
                    "what another mod writes should be taken out");
            helper.assertFalse(ChaptersAPI.hasStage(party.b.player(), E2eStages.PLANKS), "so nobody has it");
            expect(helper, log, line("adding", a, E2eStages.PLANKS, true), line("adding", a, E2eStages.PLANKS, true));
        }
        helper.succeed();
    }

    /** A team with nobody online, a player who is away and the server: no player to ask for, and a listener can still refuse. */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void grantWithoutAPlayer_canBeRefused(GameTestHelper helper) {
        Solo solo = solo(helper);
        E2eSupport.logOut(solo.player());
        MinecraftServer server = helper.getLevel().getServer();
        UUID away = solo.team().getId();
        List<String> asked = new ArrayList<>();
        Consumer<OfflineStageAddingEvent> refuse = event -> {
            asked.add(event.getStage().getPath() + " " + (event.getOwner() == null ? "server" : event.getOwner().equals(away)));
            event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(refuse);
        try {
            helper.assertTrue(ChaptersAPI.addTeamStage(server, away, E2eStages.PLANKS) == TeamStageResult.UNAVAILABLE,
                    "the API should not give it to the team");
            TeamStagesHelper.addTeamStage(solo.team(), E2eStages.PLANKS.toString());
            helper.assertTrue(StageChanges.changeAway(server, away, E2eStages.PLANKS, true) == StageChanges.Away.REFUSED,
                    "a command should not give it to the player");
            helper.assertFalse(TeamStagesHelper.hasTeamStage(solo.team(), E2eStages.PLANKS.toString()), "the team should not have it");
            helper.assertTrue(ChaptersAPI.addServerStage(server, E2eStages.SERVER) == TeamStageResult.UNAVAILABLE,
                    "nor should the server get its stage");
            helper.assertValueEqual(asked, List.of("e2e_planks true", "e2e_planks true", "e2e_planks true",
                    E2eStages.SERVER.getPath() + " server"), "what the listener was asked");
        } finally {
            NeoForge.EVENT_BUS.unregister(refuse);
        }
        helper.assertTrue(StageChanges.changeAway(server, away, E2eStages.PLANKS, true) == StageChanges.Away.CHANGED,
                "without the listener it should work");
        helper.succeed();
    }

    /** With nobody online there is still a team to compare with. */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void team_writeFollowsRequires_whileEverybodyIsAway(GameTestHelper helper) {
        Solo solo = solo(helper);
        E2eSupport.logOut(solo.player());
        TeamStagesHelper.addTeamStage(solo.team(), E2eStages.RULES.toString());
        helper.assertFalse(
                TeamStagesHelper.hasTeamStage(solo.team(), E2eStages.RULES.toString()), "the early stage should be taken out");
        TeamStagesHelper.addTeamStages(solo.team(), List.of(E2eStages.RULES.toString(), E2eStages.RULES_FIRST.toString()));
        TeamStagesHelper.removeTeamStage(solo.team(), E2eStages.RULES_FIRST.toString());
        TeamStagesHelper.addTeamStage(solo.team(), E2eStages.PLANKS.toString());
        helper.assertTrue(TeamStagesHelper.hasTeamStage(solo.team(), E2eStages.RULES.toString()),
                "a later write should leave what was there");
        helper.succeed();
    }

    /** The deed of one member is for the party. A stage of the server that a team reward writes is for everybody. */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void party_earnsTogether(GameTestHelper helper) {
        Party party = party(helper);
        //? if <26 {
        party.a.player().getAdvancements().award(
                party.a.player().server.getAdvancements().get(E2eStages.EARNED), "done");
        //?} else {
        /*party.a.player().getAdvancements().award(
                party.a.player().level().getServer().getAdvancements().get(E2eStages.EARNED), "done");
        *///?}
        helper.assertTrue(ChaptersAPI.hasStage(party.b.player(), E2eStages.EARNED), "B should share what A earned");

        ServerPlayer stranger = solo(helper).player();
        try {
            TeamStagesHelper.addTeamStage(party.team, E2eStages.SERVER.toString());
            helper.assertTrue(ChaptersAPI.hasStage(stranger, E2eStages.SERVER), "the server should have the stage now");
            helper.assertFalse(
                    TeamStagesHelper.hasTeamStage(party.team, E2eStages.SERVER.toString()), "and the team should not keep it");
        } finally {
            //? if <26 {
            ChaptersAPI.removeServerStage(stranger.server, E2eStages.SERVER);
            //?} else {
            /*ChaptersAPI.removeServerStage(stranger.level().getServer(), E2eStages.SERVER);
            *///?}
        }
        helper.assertFalse(ChaptersAPI.hasStage(party.a.player(), E2eStages.SERVER), "nobody keeps a stage of the server");
        helper.succeed();
    }

    /** A grant by team id: for a party, for a team with nobody online, and when there is no team to write to. */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void addTeamStage_byId(GameTestHelper helper) {
        Party party = party(helper);
        ServerPlayer a = party.a.player();
        ServerPlayer b = party.b.player();
        Solo away = solo(helper);
        E2eSupport.logOut(away.player());
        MinecraftServer server = helper.getLevel().getServer();
        UUID partyId = party.team.getId();
        try (StageEventLog log = new StageEventLog(a, b)) {
            helper.assertTrue(
                    ChaptersAPI.addTeamStage(server, partyId, E2eStages.PLANKS) == TeamStageResult.ADDED,
                    "the party should gain the stage");
            helper.assertTrue(
                    ChaptersAPI.hasStage(a, E2eStages.PLANKS) && ChaptersAPI.hasStage(b, E2eStages.PLANKS),
                    "both members should have it");
            expect(helper, log, line("added", a, E2eStages.PLANKS, true), line("added", b, E2eStages.PLANKS, true),
                    line("adding", a, E2eStages.PLANKS, true), line("adding", b, E2eStages.PLANKS, true));
            helper.assertTrue(
                    ChaptersAPI.addTeamStage(server, partyId, E2eStages.PLANKS) == TeamStageResult.ALREADY_PRESENT,
                    "a second grant should change nothing");

            ChaptersAPI.addTeamStage(server, a.getUUID(), E2eStages.TEASE_QUARTZ);
            helper.assertFalse(
                    ChaptersAPI.hasStage(a, E2eStages.TEASE_QUARTZ), "a player id is the personal team, not the party");
            expect(helper, log);
        }

        UUID awayId = away.team().getId();
        int revision = OwnerRevision.now();
        helper.assertTrue(
                ChaptersAPI.addTeamStage(server, awayId, E2eStages.PLANKS) == TeamStageResult.ADDED,
                "a team with nobody online should gain the stage");
        helper.assertTrue(
                EffectiveStages.view(server, away.player().getUUID()).contains(E2eStages.PLANKS),
                "the offline player should have it");
        helper.assertTrue(OwnerRevision.now() != revision, "their machines should hear about it");

        helper.assertTrue(
                ChaptersAPI.addTeamStage(server, UUID.randomUUID(), E2eStages.PLANKS) == TeamStageResult.UNAVAILABLE,
                "an unknown id has nowhere to store a stage");
        ChaptersConfig.SYNC_WITH_FTB_TEAMS.set(false);
        try {
            helper.assertTrue(
                    ChaptersAPI.addTeamStage(server, partyId, E2eStages.OR_A) == TeamStageResult.UNAVAILABLE,
                    "a team id should mean nothing while team stages are off");
        } finally {
            ChaptersConfig.SYNC_WITH_FTB_TEAMS.set(true);
        }
        helper.succeed();
    }

    /** What the lock throws out of A's inventory is kept for A, and for those who share A's stages. */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void droppedByLock_isForTheWholeParty(GameTestHelper helper) {
        Party party = party(helper);
        ServerPlayer a = party.a.player();
        ServerPlayer b = party.b.player();
        ServerPlayer stranger = solo(helper).player();
        E2eSupport.give(a, Items.PRISMARINE_SHARD, 4);
        E2eSupport.settle(a);
        ItemEntity dropped = helper.getLevel().getEntitiesOfClass(
                ItemEntity.class, a.getBoundingBox().inflate(3), entity -> entity.getItem().is(Items.PRISMARINE_SHARD)).getFirst();
        E2eSupport.grant(a, E2eStages.FULL_PRISMARINE);
        E2eSupport.grant(stranger, E2eStages.FULL_PRISMARINE);
        dropped.playerTouch(b);
        helper.assertTrue(dropped.isAlive(), "a team mate should wait for the pickup delay like anybody");
        dropped.setPickUpDelay(0);
        dropped.playerTouch(stranger);
        helper.assertTrue(dropped.isAlive(), "a player of another team should not take it");
        dropped.playerTouch(b);
        helper.assertTrue(E2eSupport.count(b, Items.PRISMARINE_SHARD) == 4, "a team mate should be able to take it");
        helper.succeed();
    }

    private static void expect(GameTestHelper helper, StageEventLog log, String... lines) {
        List<String> seen = log.drain();
        helper.assertTrue(seen.equals(List.of(lines).stream().sorted().toList()),
                "expected " + List.of(lines) + " but saw " + seen);
    }

    private static void login(Team team, ServerPlayer player) {
        //? if <26 {
        TeamEvent.PLAYER_LOGGED_IN.invoker().accept(new PlayerLoggedInAfterTeamEvent(team, player));
        //?} else {
        /*NeoForge.EVENT_BUS.post(new FTBTeamsEvent.TeamPlayerLoggedIn(new TeamPlayerLoggedInEvent.Data(team, player)));
        *///?}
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

    /** Attempt: log out in the locked dimension with locked items, and lose both stages while away. */
    @GameTest(template = "empty", batch = "chaptersteams", timeoutTicks = 80)
    public static void stageLostWhileOffline_locksAtLogin(GameTestHelper helper) {
        Solo solo = solo(helper);
        ServerPlayer player = solo.player();
        E2eSupport.grant(player, E2eStages.END_TRAVEL);
        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        //? if <26 {
        player.teleportTo(player.level().getServer().getLevel(Level.END), 0.5, 80, 0.5, 0, 0);
        //?} else {
        /*player.teleportTo(player.level().getServer().getLevel(Level.END), 0.5, 80, 0.5, Set.<Relative>of(), 0, 0, false);
        *///?}
        E2eSupport.give(player, Items.PRISMARINE_SHARD, 2);
        E2eSupport.logOut(player);
        helper.assertTrue(player.level().dimension() == Level.END, "the player should log out in the End");
        TeamStagesHelper.removeTeamStage(solo.team(), E2eStages.END_TRAVEL.toString());
        TeamStagesHelper.removeTeamStage(solo.team(), E2eStages.FULL_PRISMARINE.toString());

        ServerPlayer back = E2ePlayers.rejoin(helper, player).player();
        helper.assertTrue(back.level().dimension() == Level.OVERWORLD, "login should send the player out of the End");
        E2eSupport.settle(back);
        helper.assertTrue(E2eSupport.count(back, Items.PRISMARINE_SHARD) == 0, "the locked item should be dropped");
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
        Team team = createParty(a.player());
        join(helper, team, b.player());
        return new Party(a, b, team);
    }

    private static Team createParty(ServerPlayer owner) {
        try {
            return FTBTeamsAPI.api().getManager().createPartyTeam(owner, "e2e", null, null);
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("Could not build the e2e party", e);
        }
    }

    private static void join(GameTestHelper helper, Team team, ServerPlayer player) {
        try {
            team.getClass().getMethod("join", ServerPlayer.class).invoke(team, player);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException("Could not build the e2e party", e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not build the e2e party", e);
        }
        helper.assertTrue(team.getMembers().contains(player.getUUID()), "the player should be in the party");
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
