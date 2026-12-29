package com.gabinx.chapters.e2e.create;

import com.gabinx.chapters.api.MachineGate;
import com.gabinx.chapters.compat.kubejs.ChaptersKubeJSBridge;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.event.UnenforcedRecipes;
import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.stage.StageManager;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.equipment.sandPaper.SandPaperItemComponent;
import com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock;
import com.simibubi.create.content.kinetics.millstone.MillstoneBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.gabinx.chapters.e2e.create.CreateFixtures.MACHINES;
import static com.gabinx.chapters.e2e.create.CreateFixtures.SPEED;

/** Locked recipes in the machines of Create, for whoever placed the block that does the work. */
@GameTestHolder("chapters_create")
@PrefixGameTestTemplate(false)
public class MachineRecipeGameTests {
    /** Where the item lies. Players join at 2, 2, 2. */
    private static final BlockPos WORK = new BlockPos(4, 2, 5);
    /** Where a press, a mixer, a spout or a deployer hangs. */
    private static final BlockPos OVER = WORK.above(2);

    /** No injector is required, so this is what tells that a Create update has moved the method we hook. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void everyHookFoundItsPlace(GameTestHelper helper) {
        helper.assertTrue(HookCheck.missingAtStartup().isEmpty(), "missing hooks: " + HookCheck.missingAtStartup());
        helper.assertTrue(UnenforcedRecipes.found().keySet().stream().noneMatch(type -> type.startsWith("create:")),
                "machines that ask are not open, found " + UnenforcedRecipes.found());
        helper.succeed();
    }

    /** One line for everything of a mod. Own batch: it locks what the other tests use. */
    @GameTest(template = "empty", batch = "chapters_create_whole_mod", timeoutTicks = 40)
    public static void wholeMod_isLockedInEveryKind(GameTestHelper helper) {
        ResourceLocation stage = MACHINES.withPath("whole_mod");
        ChaptersKubeJSBridge.defineStage(stage, List.of("mod:@create", "entity:!create:super_glue"));
        helper.runAfterDelay(3, () -> {
            LockIndex index = StageManager.get().book().index();
            ChaptersKubeJSBridge.clearStage(stage);
            Map.of(ContentKind.ITEM, "wrench", ContentKind.FLUID, "honey", ContentKind.BLOCK, "millstone",
                    ContentKind.ENTITY, "contraption", ContentKind.SCREEN, "schematic_table",
                    ContentKind.RECIPE, "milling/gravel").forEach((kind, id) -> helper.assertTrue(
                            index.stages(kind).getOrDefault(ResourceLocation.fromNamespaceAndPath("create", id), Set.of()).contains(stage),
                            kind.noun() + " " + id + " should be locked"));
            helper.assertFalse(index.stages(ContentKind.ENTITY).containsKey(
                    ResourceLocation.fromNamespaceAndPath("create", "super_glue")), "an exclusion of one kind should count");
            helper.succeed();
        });
    }

    /** The mixer only has the recipe itself, whose id comes from a table that is built again when this list is another. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void listOfRecipes_isTheSameObjectUntilAReload(GameTestHelper helper) {
        RecipeManager recipes = helper.getLevel().getRecipeManager();
        helper.assertTrue(recipes.getRecipes() == recipes.getRecipes(), "a new list each time would rebuild the table each time");
        helper.succeed();
    }

    /** Two owners side by side, both fed by a hopper. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void millstone_followsTheStagesOfItsOwner(GameTestHelper helper) {
        ServerPlayer without = CreateFixtures.join(helper);
        ServerPlayer with = E2ePlayers.join(helper, false).player();
        E2eSupport.grant(with, MACHINES);
        MillstoneBlockEntity refused = millstone(helper, without, new BlockPos(2, 3, 5));
        MillstoneBlockEntity free = millstone(helper, with, new BlockPos(5, 3, 5));
        helper.startSequence()
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertTrue(free.outputInv.getStackInSlot(0).is(Items.FLINT), "the owner with the stage should get flint");
                    helper.assertTrue(refused.outputInv.getStackInSlot(0).isEmpty(), "no flint without the stage");
                    HopperBlockEntity hopper = helper.getBlockEntity(new BlockPos(2, 4, 5));
                    helper.assertValueEqual(
                            refused.inputInv.getStackInSlot(0).getCount() + hopper.getItem(0).getCount(), 4, "gravel left");
                    E2eSupport.grant(without, MACHINES);
                })
                .thenWaitUntil(() -> helper.assertTrue(
                        refused.outputInv.getStackInSlot(0).is(Items.FLINT), "the stage should start the millstone"))
                .thenSucceed();
    }

    /** By hand, because a Create machine has no screen that could open. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void drain_worksForAPlayerWhoPutsSomethingIn(GameTestHelper helper) {
        ServerPlayer owner = CreateFixtures.join(helper);
        ServerPlayer advanced = E2ePlayers.join(helper, false).player();
        E2eSupport.grant(advanced, MACHINES);
        // Another stage of the harness locks the bottle.
        E2eSupport.grant(advanced, E2eStages.USE);
        CreateFixtures.place(helper, owner, "item_drain", WORK, state -> state);
        advanced.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.HONEY_BOTTLE));
        useOnWork(helper, advanced);
        helper.assertTrue(advanced.getMainHandItem().is(Items.GLASS_BOTTLE), "the drain should take the honey");
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> CreateFixtures.insert(helper, WORK, Direction.NORTH, new ItemStack(Items.HONEY_BOTTLE)))
                .thenWaitUntil(() -> helper.assertTrue(
                        CreateFixtures.dropped(helper, Items.GLASS_BOTTLE) == 1, "it should work for whoever used it"))
                .thenSucceed();
    }

    /** The owner is saved with the block: a loaded copy still has it. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void owner_isSavedWithTheMachine(GameTestHelper helper) {
        ServerPlayer player = CreateFixtures.join(helper);
        MillstoneBlockEntity machine = millstone(helper, player, new BlockPos(2, 3, 5));
        CompoundTag saved = machine.saveWithFullMetadata(helper.getLevel().registryAccess());
        BlockEntity loaded = BlockEntity.loadStatic(
                machine.getBlockPos(), machine.getBlockState(), saved, helper.getLevel().registryAccess());
        helper.assertValueEqual(MachineGate.getOwner(loaded), player.getUUID(), "owner after a save");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void mixer_doesNotMixALockedItem(GameTestHelper helper) {
        ServerPlayer player = CreateFixtures.join(helper);
        CreateFixtures.place(helper, player, "mechanical_mixer", OVER, state -> state);
        helper.setBlock(OVER.east(), CreateFixtures.block("cogwheel").defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Axis.Y));
        CreateFixtures.motor(helper, OVER.east().below(), Direction.UP, SPEED);
        helper.setBlock(WORK, CreateFixtures.block("basin"));
        CreateFixtures.refusedThenMade(helper, player, 200,
                () -> {
                    CreateFixtures.insert(helper, WORK, Direction.UP, new ItemStack(Items.ANDESITE));
                    CreateFixtures.insert(helper, WORK, Direction.UP, new ItemStack(Items.IRON_NUGGET));
                },
                () -> helper.assertValueEqual(CreateFixtures.count(helper, WORK, Items.ANDESITE), 1, "andesite left"),
                () -> CreateFixtures.count(helper, WORK, CreateFixtures.item("andesite_alloy")) > 0);
    }

    /** A step of a sequenced assembly is refused by the id of the sequence. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void press_doesNotStartALockedSequence(GameTestHelper helper) {
        ServerPlayer player = CreateFixtures.join(helper);
        CreateFixtures.place(helper, player, "mechanical_press", OVER,
                state -> state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        CreateFixtures.motor(helper, OVER.east(), Direction.WEST, SPEED);
        helper.setBlock(WORK, CreateFixtures.block("depot"));
        CreateFixtures.refusedThenMade(helper, player, 100,
                () -> CreateFixtures.feed(helper, WORK, new ItemStack(Items.STICK)),
                () -> helper.assertValueEqual(CreateFixtures.count(helper, WORK, Items.STICK), 1, "sticks left"),
                () -> CreateFixtures.count(helper, WORK, Items.BAMBOO) > 0);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void deployer_doesNotApplyALockedRecipe(GameTestHelper helper) {
        ServerPlayer player = CreateFixtures.join(helper);
        deployerWithAlloy(helper, player);
        helper.setBlock(WORK, CreateFixtures.block("depot"));
        CreateFixtures.refusedThenMade(helper, player, 100,
                () -> CreateFixtures.feed(helper, WORK, new ItemStack(Items.STRIPPED_OAK_LOG)),
                () -> helper.assertValueEqual(CreateFixtures.count(helper, WORK, Items.STRIPPED_OAK_LOG), 1, "logs left"),
                () -> CreateFixtures.count(helper, WORK, CreateFixtures.item("andesite_casing")) > 0);
    }

    /** On a block in the world the Deployer clicks like a player, with the id of its owner. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void deployer_doesNotApplyALockedRecipeToABlock(GameTestHelper helper) {
        ServerPlayer player = CreateFixtures.join(helper);
        deployerWithAlloy(helper, player);
        CreateFixtures.refusedThenMade(helper, player, 100,
                () -> helper.setBlock(WORK, Blocks.STRIPPED_OAK_LOG),
                () -> helper.assertBlockPresent(Blocks.STRIPPED_OAK_LOG, WORK),
                () -> helper.getBlockState(WORK).is(CreateFixtures.block("andesite_casing")));
    }

    /** One wheel belongs to a player with the stage, and that is not enough. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void crushingWheels_letALockedItemPass(GameTestHelper helper) {
        ServerPlayer without = CreateFixtures.join(helper);
        ServerPlayer with = E2ePlayers.join(helper, false).player();
        E2eSupport.grant(with, MACHINES);
        BlockPos west = new BlockPos(3, 3, 5);
        CreateFixtures.place(helper, with, "crushing_wheel", west, state -> state.setValue(BlockStateProperties.AXIS, Axis.Z));
        CreateFixtures.place(helper, without, "crushing_wheel", west.east(2),
                state -> state.setValue(BlockStateProperties.AXIS, Axis.Z));
        CreateFixtures.motor(helper, west.south(), Direction.NORTH, SPEED);
        CreateFixtures.motor(helper, west.east(2).south(), Direction.NORTH, -SPEED);
        CreateFixtures.refusedThenMade(helper, without, 100,
                () -> CreateFixtures.insert(helper, west.east(), Direction.UP, new ItemStack(Items.BLAZE_ROD)),
                () -> helper.assertValueEqual(CreateFixtures.dropped(helper, Items.BLAZE_ROD), 1, "blaze rods that came out"),
                () -> CreateFixtures.dropped(helper, Items.BLAZE_POWDER) > 0);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void mechanicalCrafter_throwsALockedCraftOut(GameTestHelper helper) {
        ServerPlayer player = CreateFixtures.join(helper);
        BlockPos crafter = new BlockPos(4, 3, 5);
        CreateFixtures.place(helper, player, "mechanical_crafter", crafter,
                state -> state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        helper.setBlock(crafter.east(), CreateFixtures.block("cogwheel").defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Axis.Z));
        CreateFixtures.motor(helper, crafter.east().south(), Direction.NORTH, SPEED);
        CreateFixtures.refusedThenMade(helper, player, 100,
                () -> CreateFixtures.insert(helper, crafter, Direction.SOUTH, new ItemStack(Items.BONE)),
                () -> helper.assertValueEqual(CreateFixtures.dropped(helper, Items.BONE), 1, "bones that came out"),
                () -> CreateFixtures.dropped(helper, Items.BONE_MEAL) > 0);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void saw_letsALockedCutPass(GameTestHelper helper) {
        ServerPlayer player = CreateFixtures.join(helper);
        BlockPos saw = new BlockPos(4, 3, 5);
        CreateFixtures.place(helper, player, "mechanical_saw", saw, state -> state
                .setValue(BlockStateProperties.FACING, Direction.UP)
                .setValue(DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE, true));
        CreateFixtures.motor(helper, saw.east(), Direction.WEST, SPEED);
        // A saw that turns this way sends its items south. Without a depot there, they fall back onto it.
        BlockPos depot = saw.south();
        helper.setBlock(depot, CreateFixtures.block("depot"));
        CreateFixtures.refusedThenMade(helper, player, 100,
                () -> {
                    CreateFixtures.items(helper, depot, Direction.UP).extractItem(0, 64, false);
                    CreateFixtures.insert(helper, saw, Direction.UP, new ItemStack(Items.FEATHER));
                },
                () -> helper.assertValueEqual(CreateFixtures.count(helper, depot, Items.FEATHER), 1, "feathers that came out"),
                () -> CreateFixtures.count(helper, depot, Items.STRING) > 0);
    }

    @GameTest(template = "empty", timeoutTicks = 800)
    public static void fan_doesNotHauntALockedItem(GameTestHelper helper) {
        ServerPlayer player = CreateFixtures.join(helper);
        BlockPos fan = new BlockPos(3, 2, 5);
        CreateFixtures.place(helper, player, "encased_fan", fan,
                state -> state.setValue(BlockStateProperties.FACING, Direction.EAST));
        CreateFixtures.motor(helper, fan.west(), Direction.EAST, SPEED);
        helper.setBlock(fan.east(), Blocks.SOUL_CAMPFIRE);
        BlockPos depot = fan.east(2);
        helper.setBlock(depot, CreateFixtures.block("depot"));
        CreateFixtures.refusedThenMade(helper, player, 250,
                () -> CreateFixtures.feed(helper, depot, new ItemStack(Items.SAND)),
                () -> helper.assertValueEqual(CreateFixtures.count(helper, depot, Items.SAND), 1, "sand left"),
                () -> CreateFixtures.count(helper, depot, Items.SOUL_SAND) > 0);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void spout_doesNotFillALockedItem(GameTestHelper helper) {
        ServerPlayer player = CreateFixtures.join(helper);
        CreateFixtures.place(helper, player, "spout", OVER, state -> state);
        fluids(helper, OVER, Direction.UP).fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE);
        helper.setBlock(WORK, CreateFixtures.block("depot"));
        CreateFixtures.refusedThenMade(helper, player, 60,
                () -> CreateFixtures.feed(helper, WORK, new ItemStack(Items.DIRT)),
                () -> helper.assertValueEqual(
                        fluids(helper, OVER, Direction.UP).getFluidInTank(0).getAmount(), 1000, "water left"),
                () -> CreateFixtures.count(helper, WORK, Items.GRASS_BLOCK) > 0);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void drain_doesNotMakeALockedFluid(GameTestHelper helper) {
        ServerPlayer player = CreateFixtures.join(helper);
        CreateFixtures.place(helper, player, "item_drain", WORK, state -> state);
        CreateFixtures.refusedThenMade(helper, player, 100,
                () -> CreateFixtures.insert(helper, WORK, Direction.NORTH, new ItemStack(Items.HONEY_BOTTLE)),
                () -> helper.assertValueEqual(CreateFixtures.dropped(helper, Items.HONEY_BOTTLE), 1, "bottles that came out"),
                () -> !fluids(helper, WORK, Direction.DOWN).getFluidInTank(0).isEmpty());
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void byHand_aLockedCasingIsNotMade(GameTestHelper helper) {
        ServerPlayer player = CreateFixtures.join(helper);
        helper.setBlock(WORK, Blocks.STRIPPED_OAK_LOG);
        useOnWork(helper, player);
        helper.assertBlockPresent(Blocks.STRIPPED_OAK_LOG, WORK);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "ingots left");
        E2eSupport.grant(player, MACHINES);
        useOnWork(helper, player);
        helper.assertBlockPresent(CreateFixtures.block("copper_casing"), WORK);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void byHand_aLockedItemIsNotPolished(GameTestHelper helper) {
        ServerPlayer player = CreateFixtures.join(helper);
        polish(helper, player);
        helper.assertValueEqual(E2eSupport.count(player, CreateFixtures.item("rose_quartz")), 1, "rose quartz given back");
        E2eSupport.grant(player, MACHINES);
        polish(helper, player);
        helper.assertValueEqual(E2eSupport.count(player, CreateFixtures.item("polished_rose_quartz")), 1, "polished rose quartz");
        helper.succeed();
    }

    private static MillstoneBlockEntity millstone(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        MillstoneBlockEntity machine = CreateFixtures.place(helper, player, "millstone", pos, state -> state);
        CreateFixtures.motor(helper, pos.below(), Direction.UP, SPEED);
        helper.setBlock(pos.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        HopperBlockEntity hopper = helper.getBlockEntity(pos.above());
        hopper.setItem(0, new ItemStack(Items.GRAVEL, 4));
        return machine;
    }

    private static void deployerWithAlloy(GameTestHelper helper, ServerPlayer player) {
        CreateFixtures.place(helper, player, "deployer", OVER, state -> state
                .setValue(BlockStateProperties.FACING, Direction.DOWN)
                .setValue(DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE, true));
        CreateFixtures.motor(helper, OVER.east(), Direction.WEST, SPEED);
        helper.runAfterDelay(5, () -> CreateFixtures.insert(
                helper, OVER, Direction.NORTH, new ItemStack(CreateFixtures.item("andesite_alloy"), 4)));
    }

    private static void useOnWork(GameTestHelper helper, ServerPlayer player) {
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COPPER_INGOT, 2));
        }
        BlockPos at = helper.absolutePos(WORK);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
    }

    private static void polish(GameTestHelper helper, ServerPlayer player) {
        ItemStack paper = new ItemStack(CreateFixtures.item("sand_paper"));
        paper.set(AllDataComponents.SAND_PAPER_POLISHING, new SandPaperItemComponent(new ItemStack(CreateFixtures.item("rose_quartz"))));
        paper.finishUsingItem(helper.getLevel(), player);
    }

    private static IFluidHandler fluids(GameTestHelper helper, BlockPos pos, Direction side) {
        return helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), side);
    }
}
