package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.api.ChaptersClientAPI;
import com.gabinx.chapters.api.ChaptersExtensions;
import com.gabinx.chapters.api.LockFlag;
import com.gabinx.chapters.api.LockKind;
import com.gabinx.chapters.api.StageInfo;
import com.gabinx.chapters.api.TeamStageResult;
import com.gabinx.chapters.e2e.E2eExtension;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.e2e.StageEventLog;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.stage.ClientStageCache;
import com.gabinx.chapters.stage.ClientStageIndices;
import com.gabinx.chapters.stage.StageManager;
import dev.latvian.mods.kubejs.KubeJSPaths;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

import static com.gabinx.chapters.e2e.StageEventLog.line;

/** What other mods and scripts build on: stage events, lock queries, script reloads, commands on several players. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class ApiGameTests {
    private static final ResourceLocation BODY = ResourceLocation.fromNamespaceAndPath("chapters", "e2e_script_body");
    private static final ResourceLocation LOADED = ResourceLocation.fromNamespaceAndPath("chapters", "e2e_script_loaded");

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void events_followOneStage(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        try (StageEventLog log = new StageEventLog(player)) {
            log.refuse = true;
            helper.assertFalse(ChaptersAPI.addStage(player, E2eStages.PLANKS), "a refused add should report nothing added");
            helper.assertFalse(ChaptersAPI.hasStage(player, E2eStages.PLANKS), "a refused add should not store the stage");
            expect(helper, log, line("adding", player, E2eStages.PLANKS, false));

            log.refuse = false;
            ChaptersAPI.addStage(player, E2eStages.PLANKS);
            expect(helper, log,
                    line("added", player, E2eStages.PLANKS, false), line("adding", player, E2eStages.PLANKS, false));
            ChaptersAPI.addStage(player, E2eStages.PLANKS);
            expect(helper, log);

            log.refuse = true;
            helper.assertFalse(ChaptersAPI.removeStage(player, E2eStages.PLANKS), "a refused remove should report it");
            helper.assertTrue(ChaptersAPI.hasStage(player, E2eStages.PLANKS), "a refused remove should keep the stage");
            expect(helper, log, line("removing", player, E2eStages.PLANKS, false));

            log.refuse = false;
            ChaptersAPI.removeStage(player, E2eStages.PLANKS);
            expect(helper, log,
                    line("removed", player, E2eStages.PLANKS, false), line("removing", player, E2eStages.PLANKS, false));
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void queries_nameTheUnlockingStages(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        ResourceLocation spyglass = ResourceLocation.withDefaultNamespace("spyglass");
        //? if <26 {
        ResourceLocation end = Level.END.location();
        //?} else {
        /*ResourceLocation end = Level.END.identifier();
        *///?}

        helper.assertTrue(ChaptersAPI.isItemLocked(player, Items.PRISMARINE_SHARD), "the shard should be locked");
        helper.assertFalse(ChaptersAPI.isItemLocked(player, Items.STICK), "a free item should not be locked");
        helper.assertTrue(
                ChaptersAPI.getStagesUnlockingRecipe(player, spyglass).equals(Set.of(E2eStages.RECIPE_SPYGLASS)),
                "the recipe should name its stage");
        helper.assertFalse(ChaptersAPI.isItemLocked(player, Items.SPYGLASS), "a locked recipe leaves its output free");
        helper.assertTrue(
                ChaptersAPI.getStagesUnlockingFluid(player, Fluids.FLOWING_LAVA).contains(E2eStages.LAVA_NO_TRANSFER),
                "flowing lava should answer for lava");
        helper.assertTrue(
                ChaptersAPI.getStagesUnlockingItem(player, Items.LAVA_BUCKET).contains(E2eStages.LAVA_NO_TRANSFER),
                "a filled bucket should answer for its fluid");
        helper.assertTrue(
                ChaptersAPI.getStagesUnlockingDimension(player, end).contains(E2eStages.END_TRAVEL),
                "the End should name its stage");

        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        helper.assertTrue(
                ChaptersAPI.getStagesUnlockingItem(player, Items.PRISMARINE_SHARD).isEmpty(),
                "an unlocked item should name no stage");
        helper.succeed();
    }

    /** What {@link E2eExtension} registers in its constructor. A batch of its own: a new stage reaches every player. */
    @GameTest(template = "empty", timeoutTicks = 80, batch = "extensions")
    public static void extensions_slotsStagesAndEffectsOfAnotherMod(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        helper.assertTrue(
                ChaptersAPI.getStagesUnlockingItem(player, Items.MUSIC_DISC_5).equals(Set.of(E2eExtension.MOD_STAGE)),
                "a stage of the mod should lock its item");

        ChaptersAPI.addStage(player, E2eExtension.MOD_STAGE);
        E2eExtension.slotOf(player).setStackInSlot(0, new ItemStack(Items.MUSIC_DISC_5));
        ChaptersAPI.removeStage(player, E2eExtension.MOD_STAGE);
        helper.assertTrue(E2eExtension.slotOf(player).getStackInSlot(0).isEmpty(), "the slot of the mod should be emptied");
        helper.assertTrue(E2eExtension.timesEnforced(player) == 1, "the mod should be told to apply its locks");

        try {
            ChaptersExtensions.registerSlots(any -> List.of());
            helper.fail("an extension that comes after the mods are constructed should be refused");
        } catch (IllegalStateException expected) {
            // What is registered stays for the whole run.
        }
        helper.assertFalse(ChaptersAPI.isItemLocked(player, Items.DISC_FRAGMENT_5), "nothing defines the other stage yet");
        E2eExtension.defineLaterStage(true);
        helper.runAfterDelay(2, () -> {
            boolean locked = ChaptersAPI.isItemLocked(player, Items.DISC_FRAGMENT_5);
            boolean still = ChaptersAPI.isItemLocked(player, Items.MUSIC_DISC_5);
            E2eExtension.defineLaterStage(false);
            helper.assertTrue(locked && still, "a new revision should bring its stages within a tick");
            helper.runAfterDelay(2, () -> {
                helper.assertFalse(ChaptersAPI.isItemLocked(player, Items.DISC_FRAGMENT_5), "and take the old ones away");
                helper.succeed();
            });
        });
    }

    /** Without team stages the id is an online player's, and the grant is an ordinary one that a listener can refuse. */
    @GameTest(template = "empty", timeoutTicks = 80)
    public static void addTeamStage_withoutTeams(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        try (StageEventLog log = new StageEventLog(player)) {
            log.refuse = true;
            helper.assertTrue(grantById(player) == TeamStageResult.UNAVAILABLE, "a refused grant stored nothing");
            log.refuse = false;
            helper.assertTrue(grantById(player) == TeamStageResult.ADDED, "an online player should gain the stage");
            helper.assertTrue(grantById(player) == TeamStageResult.ALREADY_PRESENT, "a second grant should change nothing");
        }
        E2eSupport.logOut(player);
        helper.assertTrue(grantById(player) == TeamStageResult.UNAVAILABLE, "an offline player cannot be written to");
        helper.succeed();
    }

    private static TeamStageResult grantById(ServerPlayer player) {
        return ChaptersAPI.addTeamStage(player.level().getServer(), player.getUUID(), E2eStages.PLANKS);
    }

    /** Runs on a dedicated server, so it also proves that the class loads there. Nothing else here reads the mirror. */
    @GameTest(template = "empty", timeoutTicks = 80)
    public static void clientApi_answersFromTheMirror(GameTestHelper helper) {
        helper.assertFalse(ChaptersClientAPI.isLocked(Items.PRISMARINE_SHARD), "nothing is locked before a sync");
        StageManager stages = StageManager.get();
        try {
            ClientStageIndices.replace(stages.book().index());
            helper.assertTrue(
                    ChaptersClientAPI.getLockingStages(Items.PRISMARINE_SHARD).equals(Set.of(E2eStages.FULL_PRISMARINE)),
                    "a locked item should name its stage");
            helper.assertFalse(ChaptersClientAPI.isLocked(Items.STICK), "a free item should not be locked");
            helper.assertTrue(
                    ChaptersClientAPI.getLockingStages(Fluids.FLOWING_LAVA).contains(E2eStages.LAVA_NO_TRANSFER),
                    "flowing lava should answer for lava");
            helper.assertTrue(ChaptersClientAPI.isLocked(Items.LAVA_BUCKET), "a filled bucket should answer for its fluid");

            ClientStageCache.set(Set.of(E2eStages.FULL_PRISMARINE));
            helper.assertTrue(
                    ChaptersClientAPI.getStages().equals(Set.of(E2eStages.FULL_PRISMARINE)), "the stages should be the synced ones");
            helper.assertFalse(ChaptersClientAPI.isLocked(Items.PRISMARINE_SHARD), "an owned stage should unlock");
        } finally {
            ClientStageCache.set(Set.of());
            ClientStageIndices.replace(LockIndex.EMPTY);
        }
        helper.succeed();
    }

    /** Own batch: {@code @a} also reaches the players of the other tests. */
    @GameTest(template = "empty", batch = "chapterscommand", timeoutTicks = 80)
    public static void command_acceptsSeveralPlayers(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer a = E2ePlayers.join(helper).player();
        ServerPlayer b = E2ePlayers.join(helper).player();
        ChaptersAPI.addStage(a, E2eStages.PLANKS);
        run(helper, "chapters add @a " + E2eStages.PLANKS);
        helper.assertTrue(
                ChaptersAPI.hasStage(a, E2eStages.PLANKS) && ChaptersAPI.hasStage(b, E2eStages.PLANKS),
                "add @a should reach the player who lacks the stage");
        run(helper, "chapters remove @a " + E2eStages.PLANKS);
        helper.assertFalse(
                ChaptersAPI.hasStage(a, E2eStages.PLANKS) || ChaptersAPI.hasStage(b, E2eStages.PLANKS),
                "remove @a should reach both players");
        helper.succeed();
    }

    /**
     * Listeners and lock queries from a real script, then what a script reload does to stages: one that left the
     * script body goes, unless a script failed. Own batch, because a reload also resets the scripts for other tests.
     */
    @GameTest(template = "empty", batch = "chapterskubejs", timeoutTicks = 1200)
    public static void kubejs_eventsQueriesAndReload(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined joined = E2ePlayers.join(helper);
        // Asks for the index now. During a tick the game holds an answer back, and it would count as one of a reload.
        joined.drainPayloads();
        ServerPlayer player = joined.player();
        String listeners = """
                ChaptersEvents.stageAdded('chapters:e2e_planks', event => {
                  const stages = PlayerStages.of(event.player)
                  if (event.stage == 'chapters:e2e_planks' && !event.fromTeam
                      && stages.isLocked('minecraft:prismarine_shard')
                      && stages.isLocked('fluid:minecraft:lava')
                      && stages.isLocked('dimension:minecraft:the_end')
                      && stages.isLocked('block:minecraft:dragon_egg')
                      && stages.isLocked('screen:minecraft:hopper')
                      && !stages.isLocked('minecraft:stick')
                      && stages.unlockedBy('recipe:minecraft:spyglass')[0] == 'chapters:e2e_recipe_spyglass') {
                    stages.add('chapters:e2e_tease_quartz')
                  }
                })
                ChaptersEvents.stageRemoved(event => {
                  if (event.stage == 'chapters:e2e_planks') PlayerStages.of(event.player).remove('chapters:e2e_tease_quartz')
                })
                """;
        String stages = """
                ChaptersEvents.defineStage('chapters:e2e_script_body', [
                  'minecraft:bedrock',
                  '#minecraft:coals', '!minecraft:coal',
                  { id: 'minecraft:goat_horn', predicates: { 'minecraft:damage': { durability: { min: 5 } } },
                    withStages: ['chapters:e2e_planks'] }
                ], { hideInJei: false, requires: ['chapters:e2e_planks'] })
                ServerEvents.loaded(() => ChaptersEvents.defineStage('chapters:e2e_script_loaded', ['minecraft:barrier']))
                """;
        AtomicReference<CompletableFuture<Void>> resourceReload = new AtomicReference<>();
        helper.startSequence()
                .thenExecute(() -> {
                    reloadScripts(helper, listeners + stages);
                    E2eSupport.grant(player, E2eStages.PLANKS);
                    helper.assertTrue(
                            ChaptersAPI.hasStage(player, E2eStages.TEASE_QUARTZ),
                            "the stageAdded listener should have run and seen the locks");
                    E2eSupport.revoke(player, E2eStages.PLANKS);
                    helper.assertFalse(
                            ChaptersAPI.hasStage(player, E2eStages.TEASE_QUARTZ), "the stageRemoved listener should have run");
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(isDefined(BODY), "a stage in the script body should apply on a script reload");
                    StageInfo body = ChaptersAPI.getStage(BODY).orElseThrow();
                    helper.assertTrue(body.requires().equals(Set.of(E2eStages.PLANKS)), "a script should set what a stage requires");
                    StageInfo.Entry horn = body.entries(LockKind.ITEM).get(2);
                    helper.assertTrue(
                            horn.components().equals(Optional.of(
                                    "{\"predicates\":{\"minecraft:damage\":{\"durability\":{\"min\":5}}}}"))
                                    && horn.withStages().equals(Set.of(E2eStages.PLANKS))
                                    && !horn.flags().contains(LockFlag.HIDE_IN_RECIPE_VIEWERS),
                            "a script entry should keep its options, found " + horn);
                    helper.assertTrue(ChaptersAPI.isItemLocked(player, Items.CHARCOAL), "a script tag should lock");
                    helper.assertFalse(ChaptersAPI.isItemLocked(player, Items.COAL), "a script exclusion should not lock");
                    helper.assertFalse(isDefined(LOADED), "KubeJS does not fire ServerEvents.loaded on a script reload");
                    reloadScripts(helper, "ChaptersEvents.notAThing()\n");
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(isDefined(BODY), "a script error should not open the locks of a missing stage");
                    reloadScripts(helper, "");
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertFalse(isDefined(BODY), "a stage deleted from the script should go on a script reload");
                    writeScript(stages);
                    joined.drainPayloads();
                    resourceReload.set(reloadResources(helper));
                })
                .thenWaitUntil(() -> helper.assertTrue(resourceReload.get().isDone(), "the resource reload should end"))
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(isDefined(BODY), "/reload should run the script body too");
                    long sent = joined.drainPayloads().stream().filter(E2ePlayers::bringsLocks).count();
                    helper.assertTrue(sent == 1, "a reload with script stages should send its locks once, sent " + sent);
                    deleteScript();
                    // Must stay the last reload: after a script reload alone, this KubeJS build sends null to the next login.
                    resourceReload.set(reloadResources(helper));
                })
                .thenWaitUntil(() -> helper.assertTrue(resourceReload.get().isDone(), "the resource reload should end"))
                .thenSucceed();
    }

    private static boolean isDefined(ResourceLocation stage) {
        return StageManager.get().get(stage).isPresent();
    }

    private static void expect(GameTestHelper helper, StageEventLog log, String... lines) {
        List<String> seen = log.drain();
        helper.assertTrue(seen.equals(List.of(lines).stream().sorted().toList()),
                "expected " + List.of(lines) + " but saw " + seen);
    }

    private static Path script() {
        return KubeJSPaths.SERVER_SCRIPTS.resolve("chapters_e2e_tmp.js");
    }

    private static void reloadScripts(GameTestHelper helper, String content) {
        writeScript(content);
        run(helper, "kubejs reload server-scripts");
    }

    private static CompletableFuture<Void> reloadResources(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        return server.reloadResources(server.getPackRepository().getSelectedIds());
    }

    private static void writeScript(String content) {
        try {
            Files.createDirectories(script().getParent());
            Files.writeString(script(), content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void deleteScript() {
        try {
            Files.deleteIfExists(script());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void run(GameTestHelper helper, String command) {
        MinecraftServer server = helper.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }
}
