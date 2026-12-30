package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.ChaptersRegistries;
import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.stage.ServerStages;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

//? if >=26 {
/*import net.minecraft.world.entity.MobSpawnType;
import java.util.Set;
*///?}

/** Stages that the game gives by itself, through {@code grantedBy}, and those of the whole server. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class EarnGameTests {
    private static final BlockPos SPOT = new BlockPos(3, 1, 3);

    /** Each of the four, by what the game itself does then, with a player of its own. */
    @GameTest(template = "empty", batch = "chaptersearn", timeoutTicks = 80)
    public static void grantedBy_followsTheGame(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        earns(helper, "an advancement", player -> player.getAdvancements().award(advancement(player), "done"));
        earns(helper, "a kill", player -> kill(helper, player, EntityType.RABBIT));
        earns(helper, "a dimension", player -> {
            E2eSupport.grant(player, E2eStages.NETHER_TRAVEL);
            ServerLevel nether = player.level().getServer().getLevel(Level.NETHER);
            //? if <26 {
            player.teleportTo(nether, 0.5, 80, 0.5, 0, 0);
            //?} else {
            /*player.teleportTo(nether, 0.5, 80, 0.5, Set.of(), 0, 0, true);
            *///?}
        });
        earns(helper, "an item from the ground", player -> {
            E2eSupport.offerPickup(helper, player, Items.DISC_FRAGMENT_5);
            tickInventory(player);
        });

        ServerPlayer other = E2ePlayers.join(helper).player();
        kill(helper, FakePlayerFactory.getMinecraft(helper.getLevel()), EntityType.RABBIT);
        kill(helper, other, EntityType.PIG);
        helper.assertFalse(ChaptersAPI.hasStage(other, E2eStages.EARNED), "another mob, or the kill of a machine, gives nothing");
        helper.succeed();
    }

    private interface Deed {
        void of(ServerPlayer player);
    }

    private static void earns(GameTestHelper helper, String what, Deed deed) {
        ServerPlayer player = E2ePlayers.join(helper).player();
        helper.assertFalse(ChaptersAPI.hasStage(player, E2eStages.EARNED), "nobody starts with the stage");
        deed.of(player);
        helper.assertTrue(ChaptersAPI.hasStage(player, E2eStages.EARNED), what + " should give the stage");
    }

    /** An operator takes the stage away. Opening a chest with the item in hand must not bring it back, a new kill does. */
    @GameTest(template = "empty", batch = "chaptersearn", timeoutTicks = 80)
    public static void grantedBy_countsAnItemOnce(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        give(player, Items.DISC_FRAGMENT_5);
        E2eSupport.revoke(player, E2eStages.EARNED);
        give(player, Items.DISC_FRAGMENT_5);
        E2eSupport.logOut(player);
        player = E2ePlayers.rejoin(helper, player).player();
        helper.assertFalse(ChaptersAPI.hasStage(player, E2eStages.EARNED), "the item in the inventory should not count again");
        kill(helper, player, EntityType.RABBIT);
        helper.assertTrue(ChaptersAPI.hasStage(player, E2eStages.EARNED), "a new kill should count");
        helper.succeed();
    }

    /** The horn comes first, and is not lost: not while the stage before it is missing, and not with a restart. */
    @GameTest(template = "empty", batch = "chaptersearn", timeoutTicks = 80)
    public static void grantedBy_waitsForWhatTheStageRequires(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        give(player, Items.GOAT_HORN);
        helper.assertFalse(ChaptersAPI.hasStage(player, E2eStages.EARNED_NEXT), "the stage requires another one");
        E2eSupport.logOut(player);
        player = E2ePlayers.rejoin(helper, player).player();
        helper.assertFalse(ChaptersAPI.hasStage(player, E2eStages.EARNED_NEXT), "a login changes nothing about that");
        E2eSupport.grant(player, E2eStages.EARNED);
        helper.assertTrue(ChaptersAPI.hasStage(player, E2eStages.EARNED_NEXT), "it should come with the last one it requires");
        helper.succeed();
    }

    /** The pack gets the stage after the player got the advancement, as in any world in progress. */
    @GameTest(template = "empty", batch = "chaptersearn", timeoutTicks = 80)
    public static void grantedBy_countsAnOldAdvancementAtLogin(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        player.getAdvancements().award(advancement(player), "done");
        E2eSupport.revoke(player, E2eStages.EARNED);
        player.removeData(ChaptersRegistries.EARNED_STAGES);
        for (String login : new String[] {"first", "second"}) {
            E2eSupport.logOut(player);
            player = E2ePlayers.rejoin(helper, player).player();
            helper.assertTrue(ChaptersAPI.hasStage(player, E2eStages.EARNED) == login.equals("first"),
                    "only the first login should count the advancement, not the " + login);
            E2eSupport.revoke(player, E2eStages.EARNED);
        }
        helper.succeed();
    }

    /** Own batch: everybody on the server has the stage meanwhile. */
    @GameTest(template = "empty", batch = "chaptersserverstage", timeoutTicks = 80)
    public static void globalStage_isForEverybody(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer hunter = E2ePlayers.join(helper).player();
        E2ePlayers.Joined other = E2ePlayers.join(helper);
        helper.assertTrue(ChaptersAPI.isItemLocked(other.player(), Items.NAUTILUS_SHELL), "nobody has the stage yet");
        other.drainPayloads();
        try {
            kill(helper, hunter, EntityType.TURTLE);
            for (ServerPlayer player : new ServerPlayer[] {hunter, other.player(), E2ePlayers.join(helper).player()}) {
                helper.assertTrue(ChaptersAPI.hasStage(player, E2eStages.SERVER), "one kill should be enough for everybody");
                helper.assertFalse(ChaptersAPI.isItemLocked(player, Items.NAUTILUS_SHELL), "and open what the stage locks");
            }
            helper.assertTrue(other.drainedStagesContain(E2eStages.SERVER), "the client of the other player should be told");

            give(other.player(), Items.NAUTILUS_SHELL);
            command(helper, "remove @server " + E2eStages.SERVER);
            helper.assertFalse(ChaptersAPI.hasStage(hunter, E2eStages.SERVER), "the server lost it, so everybody did");
            helper.assertTrue(E2eSupport.count(other.player(), Items.NAUTILUS_SHELL) == 0, "and may not keep the item");
            command(helper, "add @server " + E2eStages.SERVER);
            helper.assertTrue(ChaptersAPI.hasStage(hunter, E2eStages.SERVER), "a command should do the same as the kill");
            command(helper, "add @server " + E2eStages.PLANKS);
            helper.assertFalse(ServerStages.view().contains(E2eStages.PLANKS), "a stage that is not global stays out");
        } finally {
            ChaptersAPI.removeServerStage(helper.getLevel().getServer(), E2eStages.SERVER);
        }
        helper.succeed();
    }

    private static void command(GameTestHelper helper, String command) {
        var server = helper.getLevel().getServer();
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), "chapters " + command);
    }

    private static AdvancementHolder advancement(ServerPlayer player) {
        return player.level().getServer().getAdvancements().get(E2eStages.EARNED);
    }

    private static void give(ServerPlayer player, Item item) {
        player.getInventory().add(new ItemStack(item));
        tickInventory(player);
    }

    /** What the tick of a player does: a mock connection has none. */
    private static void tickInventory(ServerPlayer player) {
        player.containerMenu.broadcastChanges();
    }

    private static void kill(GameTestHelper helper, ServerPlayer player, EntityType<? extends LivingEntity> type) {
        //? if <26 {
        LivingEntity victim = type.create(helper.getLevel());
        //?} else {
        /*LivingEntity victim = type.create(helper.getLevel(), MobSpawnType.COMMAND);
        *///?}
        victim.setPos(helper.absoluteVec(SPOT.getCenter()));
        helper.getLevel().addFreshEntity(victim);
        //? if <26 {
        victim.hurt(helper.getLevel().damageSources().playerAttack(player), 1000);
        //?} else {
        /*victim.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1000);
        *///?}
        helper.assertTrue(victim.isDeadOrDying(), "the victim should die");
        victim.discard();
    }
}
