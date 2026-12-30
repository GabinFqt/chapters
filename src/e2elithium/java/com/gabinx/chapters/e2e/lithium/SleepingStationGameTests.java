package com.gabinx.chapters.e2e.lithium;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.compat.kubejs.ChaptersKubeJSBridge;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.stage.StageChanges;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import net.caffeinemc.mods.lithium.common.block.entity.SleepingBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/**
 * Lithium takes a station that has nothing to do out of the tick until its content changes. A refused one has nothing to
 * do either, and a stage changes nothing in it. The stations tick by themselves here: only that shows whether they wake.
 */
@GameTestHolder("chapters_lithium")
@PrefixGameTestTemplate(false)
public class SleepingStationGameTests {
    /** A stage of the whole server. Locks glass. */
    private static final ResourceLocation SERVER = ResourceLocation.fromNamespaceAndPath("chapters_lithium", "server");
    private static final BlockPos FURNACE = new BlockPos(2, 2, 5);
    private static final BlockPos STAND = new BlockPos(4, 2, 5);
    private static final BlockPos CRAFTER = new BlockPos(6, 2, 5);
    private static final int ASLEEP = 30;
    private static final int AWAKE = 20;

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void everyHookFoundItsPlace(GameTestHelper helper) {
        helper.assertTrue(HookCheck.missingAtStartup().isEmpty(), "missing hooks: " + HookCheck.missingAtStartup());
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "lithium_own", timeoutTicks = 200)
    public static void stations_startWithTheStageOfTheirOwner(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper).player();
        Stations stations = Stations.place(helper, owner);
        stations.startAfter(() -> E2eSupport.grant(owner, E2eStages.STATIONS));
    }

    /** Without teams the stage waits for the next login of its player, and so do their stations. */
    @GameTest(template = "empty", batch = "lithium_own", timeoutTicks = 200)
    public static void stations_startWhenTheirOwnerComesBackToAStage(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper).player();
        Stations stations = Stations.place(helper, owner);
        E2eSupport.logOut(owner);
        stations.startAfter(() -> {
            //? if <26 {
            StageChanges.changeAway(owner.server, owner.getUUID(), E2eStages.STATIONS, true);
            //?} else {
            /*StageChanges.changeAway(owner.level().getServer(), owner.getUUID(), E2eStages.STATIONS, true);
            *///?}
            E2ePlayers.rejoin(helper, owner);
        });
    }

    @GameTest(template = "empty", batch = "lithium_teams", timeoutTicks = 200)
    public static void stations_startWithTheStageOfATeam(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ChaptersConfig.SYNC_WITH_FTB_TEAMS.set(true);
        ServerPlayer owner = E2ePlayers.join(helper).player();
        Stations stations = Stations.place(helper, owner);
        stations.startAfter(() -> giveToTheTeamOf(helper, owner));
    }

    @GameTest(template = "empty", batch = "lithium_teams", timeoutTicks = 200)
    public static void stations_startWithTheStageOfATeamThatIsAway(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ChaptersConfig.SYNC_WITH_FTB_TEAMS.set(true);
        ServerPlayer owner = E2ePlayers.join(helper).player();
        Stations stations = Stations.place(helper, owner);
        E2eSupport.logOut(owner);
        stations.startAfter(() -> giveToTheTeamOf(helper, owner));
    }

    /** The stage comes to somebody else: the last player who used the furnace, or the whole server. */
    @GameTest(template = "empty", batch = "lithium_others", timeoutTicks = 200)
    public static void furnace_startsWithAStageThatItsOwnerDidNotGet(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper).player();
        ServerPlayer user = E2ePlayers.join(helper).player();
        // With a stage that the owner lacks, or the furnace would not remember them.
        E2eSupport.grant(user, E2eStages.OR_A);
        BlockEntity used = placeFurnace(helper, owner, FURNACE, Items.CACTUS);
        BlockEntity ofTheServer = placeFurnace(helper, owner, STAND, Items.SAND);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(used.getBlockPos()), Direction.UP, used.getBlockPos(), false);
        user.gameMode.useItemOn(user, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
        user.closeContainer();
        E2eSupport.logOut(owner);
        MinecraftServer server = helper.getLevel().getServer();
        helper.startSequence()
                .thenIdle(ASLEEP)
                .thenExecute(() -> {
                    assertAsleep(helper, used);
                    assertAsleep(helper, ofTheServer);
                    E2eSupport.grant(user, E2eStages.STATIONS);
                    ChaptersAPI.addServerStage(server, SERVER);
                })
                .thenIdle(AWAKE)
                .thenExecute(() -> {
                    ChaptersAPI.removeServerStage(server, SERVER);
                    helper.assertTrue(isLit(helper, used), "the stage of its last user should start the furnace");
                    helper.assertTrue(isLit(helper, ofTheServer), "and one of the whole server the other");
                })
                .thenSucceed();
    }

    /** A reload, or a script here, that no longer locks what the furnace makes. */
    @GameTest(template = "empty", batch = "lithium_locks", timeoutTicks = 200)
    public static void furnace_startsWhenTheLockGoes(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ResourceLocation stage = ResourceLocation.fromNamespaceAndPath("chapters_lithium", "scripted");
        ChaptersKubeJSBridge.defineStage(stage, List.of("minecraft:terracotta"));
        BlockEntity furnace = placeFurnace(helper, E2ePlayers.join(helper).player(), FURNACE, Items.CLAY);
        // The stages of scripts count from the end of the tick, and a furnace that has started stops by itself.
        helper.startSequence()
                .thenIdle(ASLEEP)
                .thenExecute(() -> {
                    ChaptersKubeJSBridge.clearStage(stage);
                    assertAsleep(helper, furnace);
                })
                .thenIdle(AWAKE)
                .thenExecute(() -> helper.assertTrue(isLit(helper, furnace), "the furnace should start without the lock"))
                .thenSucceed();
    }

    private static void giveToTheTeamOf(GameTestHelper helper, ServerPlayer owner) {
        UUID team = FTBTeamsAPI.api().getManager().getTeamForPlayerID(owner.getUUID()).orElseThrow().getId();
        ChaptersAPI.addTeamStage(helper.getLevel().getServer(), team, E2eStages.STATIONS);
    }

    /** One of each station of the game that asks for its owner, with all it needs to make something locked. */
    private record Stations(
            GameTestHelper helper, BlockEntity furnace, BrewingStandBlockEntity stand, CrafterBlockEntity crafter) {
        static Stations place(GameTestHelper helper, ServerPlayer owner) {
            BlockEntity furnace = placeFurnace(helper, owner, FURNACE, Items.CACTUS);
            BrewingStandBlockEntity stand = (BrewingStandBlockEntity) helper.getLevel().getBlockEntity(
                    E2eSupport.placeAs(helper, owner, Items.BREWING_STAND, STAND));
            stand.setItem(0, PotionContents.createItemStack(Items.POTION, Potions.WATER));
            stand.setItem(3, new ItemStack(Items.GUNPOWDER));
            stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
            CrafterBlockEntity crafter = (CrafterBlockEntity) helper.getLevel().getBlockEntity(
                    E2eSupport.placeAs(helper, owner, Items.CRAFTER, CRAFTER));
            crafter.setItem(0, new ItemStack(Items.BONE, 2));
            helper.setBlock(CRAFTER.above(), Blocks.REDSTONE_BLOCK);
            return new Stations(helper, furnace, stand, crafter);
        }

        /** Runs the test to its end. */
        void startAfter(Runnable stage) {
            helper.startSequence()
                    .thenIdle(ASLEEP)
                    .thenExecute(() -> {
                        assertAsleep(helper, furnace);
                        assertAsleep(helper, stand);
                        helper.assertTrue(crafter.getItem(0).getCount() == 2, "the locked Crafter should keep its ingredients");
                        helper.setBlock(CRAFTER.above(), Blocks.AIR);
                        stage.run();
                    })
                    .thenIdle(AWAKE / 2)
                    .thenExecute(() -> helper.setBlock(CRAFTER.above(), Blocks.REDSTONE_BLOCK))
                    .thenIdle(AWAKE / 2)
                    .thenExecute(() -> {
                        //? if <26 {
                        boolean brews = stand.saveWithoutMetadata(helper.getLevel().registryAccess()).getShort("BrewTime") > 0;
                        //?} else {
                        /*boolean brews = stand.saveWithoutMetadata(helper.getLevel().registryAccess()).getShortOr("BrewTime", (short) 0) > 0;
                        *///?}
                        boolean crafted = crafter.getItem(0).getCount() == 1;
                        helper.assertTrue(isLit(helper, furnace) && brews && crafted, "a second after the stage, furnace: "
                                + isLit(helper, furnace) + ", brewing stand: " + brews + ", Crafter: " + crafted);
                    })
                    .thenSucceed();
        }
    }

    private static BlockEntity placeFurnace(GameTestHelper helper, ServerPlayer owner, BlockPos at, Item input) {
        AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) helper.getLevel().getBlockEntity(
                E2eSupport.placeAs(helper, owner, Items.FURNACE, at));
        furnace.setItem(1, new ItemStack(Items.COAL));
        furnace.setItem(0, new ItemStack(input));
        return furnace;
    }

    private static boolean isLit(GameTestHelper helper, BlockEntity furnace) {
        return helper.getLevel().getBlockState(furnace.getBlockPos()).getValue(AbstractFurnaceBlock.LIT);
    }

    /** Otherwise the test would say nothing: the station would start without being woken. */
    private static void assertAsleep(GameTestHelper helper, BlockEntity station) {
        helper.assertTrue(((SleepingBlockEntity) station).isSleeping(), "Lithium should have stopped " + station.getBlockState());
    }
}
