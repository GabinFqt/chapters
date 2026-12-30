package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

//? if <26 {
import net.minecraft.world.InteractionResultHolder;
//?} else {
/*import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import org.jetbrains.annotations.Nullable;
*///?}

/**
 * Sections 5 to 7, server side. {@link FluidUtil} and the vanilla bucket item are both gated.
 */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class CraftAndFluidGameTests {
    private static final BlockPos FLUID_POS = new BlockPos(4, 1, 4);

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void spyglassRecipe_blockedUntilStage(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        ItemStack[] grid = spyglassGrid();
        helper.assertTrue(E2eSupport.craft(player, grid).isEmpty(), "spyglass recipe should be blocked");
        E2eSupport.grant(player, E2eStages.RECIPE_SPYGLASS);
        helper.assertTrue(E2eSupport.craft(player, grid).is(Items.SPYGLASS), "unlocked spyglass recipe should craft");
        E2eSupport.give(player, Items.SPYGLASS, 1);
        E2eSupport.fireCrafted(player, new ItemStack(Items.SPYGLASS), grid);
        helper.assertTrue(E2eSupport.count(player, Items.SPYGLASS) >= 1, "unlocked craft should keep the spyglass");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 80)
    public static void lava_transferAllowedAndBucketDrops(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        helper.setBlock(FLUID_POS, Blocks.LAVA.defaultBlockState());
        FluidActionResult picked = FluidUtil.tryPickUpFluid(
                new ItemStack(Items.BUCKET), player, helper.getLevel(), helper.absolutePos(FLUID_POS), Direction.UP);
        helper.assertTrue(picked.isSuccess(), "lava pickup should be allowed when preventTransfer is off");
        BlockPos placeAt = helper.absolutePos(FLUID_POS.offset(1, 0, 0));
        helper.getLevel().setBlock(placeAt, Blocks.AIR.defaultBlockState(), 3);
        ItemStack lavaBucket = new ItemStack(Items.LAVA_BUCKET);
        player.setItemInHand(InteractionHand.MAIN_HAND, lavaBucket.copy());
        FluidStack lava = FluidUtil.getFluidContained(lavaBucket).orElse(FluidStack.EMPTY);
        FluidActionResult placed = FluidUtil.tryPlaceFluid(
                player,
                helper.getLevel(),
                InteractionHand.MAIN_HAND,
                placeAt,
                lavaBucket,
                lava);
        helper.assertTrue(
                placed.isSuccess(),
                "lava place should be allowed when preventTransfer is off (fluid " + lava + ", block "
                        + helper.getLevel().getBlockState(placeAt) + ")");
        E2eSupport.give(player, Items.LAVA_BUCKET, 1);
        helper.runAfterDelay(1, () -> {
            E2eSupport.settle(player);
            helper.assertTrue(E2eSupport.count(player, Items.LAVA_BUCKET) == 0, "lava bucket should still drop");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 80)
    public static void water_transferBlockedUntilStage(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        helper.setBlock(FLUID_POS, Blocks.WATER.defaultBlockState());
        FluidActionResult picked = FluidUtil.tryPickUpFluid(
                new ItemStack(Items.BUCKET), player, helper.getLevel(), helper.absolutePos(FLUID_POS), Direction.UP);
        helper.assertFalse(picked.isSuccess(), "water pickup should be blocked");
        helper.assertTrue(
                helper.getLevel().getBlockState(helper.absolutePos(FLUID_POS)).is(Blocks.WATER),
                "blocked pickup should leave the source");
        FluidActionResult placed = FluidUtil.tryPlaceFluid(
                player,
                helper.getLevel(),
                InteractionHand.MAIN_HAND,
                helper.absolutePos(FLUID_POS.offset(1, 0, 0)),
                new ItemStack(Items.WATER_BUCKET),
                new FluidStack(Fluids.WATER, 1000));
        helper.assertFalse(placed.isSuccess(), "water place should be blocked");
        E2eSupport.give(player, Items.WATER_BUCKET, 1);
        helper.runAfterDelay(1, () -> {
            E2eSupport.settle(player);
            helper.assertTrue(E2eSupport.count(player, Items.WATER_BUCKET) == 0, "water bucket should drop");
            E2eSupport.grant(player, E2eStages.WATER_TRANSFER);
            FluidActionResult unlocked = FluidUtil.tryPickUpFluid(
                    new ItemStack(Items.BUCKET), player, helper.getLevel(), helper.absolutePos(FLUID_POS), Direction.UP);
            helper.assertTrue(unlocked.isSuccess(), "unlocked water pickup should succeed");
            helper.succeed();
        });
    }

    /** NeoForge's newer helper, which tanks of other mods use: into and out of a tank, from and to the world. */
    //? if >=26 {
    /*@GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void newerFluidHelper_followsFluidLocks(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        helper.assertTrue(useTank(player, Items.BUCKET, Fluids.WATER) == 1000, "locked water should stay in the tank");
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "the bucket should stay empty");
        helper.assertTrue(useTank(player, Items.WATER_BUCKET, Fluids.EMPTY) == 0, "locked water should not enter a tank");
        helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), "the bucket should stay full");
        helper.assertTrue(useTank(player, Items.BUCKET, Fluids.LAVA) == 0, "a fluid without the lock should move");
        helper.assertFalse(takeAndPlaceWater(helper, player, false), "locked water should not be taken from the world");
        helper.assertFalse(takeAndPlaceWater(helper, player, true), "locked water should not be placed");
        helper.assertTrue(takeAndPlaceWater(helper, null, false), "a machine without a player should take water");
        helper.assertTrue(takeAndPlaceWater(helper, null, true), "a machine without a player should place water");

        E2eSupport.grant(player, E2eStages.WATER_TRANSFER);
        helper.assertTrue(useTank(player, Items.BUCKET, Fluids.WATER) == 0, "unlocked water should leave the tank");
        helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), "the bucket should be full");
        helper.assertTrue(useTank(player, Items.WATER_BUCKET, Fluids.EMPTY) == 1000, "unlocked water should enter a tank");
        helper.assertTrue(takeAndPlaceWater(helper, player, false), "unlocked water should be taken from the world");
        helper.assertTrue(takeAndPlaceWater(helper, player, true), "unlocked water should be placed");
        helper.succeed();
    }

    /^* Right clicks a tank that holds one bucket of {@code fluid}, or nothing. Gives what is in it after. ^/
    private static long useTank(ServerPlayer player, Item held, Fluid fluid) {
        FluidStacksResourceHandler tank = tankWith(fluid);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(held));
        net.neoforged.neoforge.transfer.fluid.FluidUtil.interactWithFluidHandler(
                player, InteractionHand.MAIN_HAND, null, tank, null);
        return tank.getAmountAsLong(0);
    }

    private static boolean takeAndPlaceWater(GameTestHelper helper, @Nullable ServerPlayer player, boolean place) {
        helper.setBlock(FLUID_POS, place ? Blocks.AIR : Blocks.WATER);
        BlockPos pos = helper.absolutePos(FLUID_POS);
        FluidStack moved = place
                ? net.neoforged.neoforge.transfer.fluid.FluidUtil.tryPlaceFluid(
                        tankWith(Fluids.WATER), player, helper.getLevel(), pos, false, null)
                : net.neoforged.neoforge.transfer.fluid.FluidUtil.tryPickupFluid(
                        tankWith(Fluids.EMPTY), player, helper.getLevel(), pos, Direction.UP, null);
        boolean isWater = helper.getLevel().getBlockState(pos).is(Blocks.WATER);
        helper.assertTrue(moved.isEmpty() ? isWater != place : isWater == place, "the world should agree with the answer");
        return !moved.isEmpty();
    }

    private static FluidStacksResourceHandler tankWith(Fluid fluid) {
        FluidStacksResourceHandler tank = new FluidStacksResourceHandler(1, 1000);
        if (fluid != Fluids.EMPTY) {
            tank.set(0, FluidResource.of(fluid), 1000);
        }
        return tank;
    }
    *///?}

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void vanillaWater_blockedUntilStage(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        BlockPos target = new BlockPos(2, 2, 4);
        BlockPos placedAt = new BlockPos(2, 2, 3);
        helper.setBlock(target, Blocks.STONE.defaultBlockState());
        //? if <26 {
        InteractionResultHolder<ItemStack> placeBlocked = useBucket(player, Items.WATER_BUCKET);
        helper.assertTrue(placeBlocked.getResult() == InteractionResult.FAIL, "a vanilla water bucket should refuse to place");
        //?} else {
        /*InteractionResult placeBlocked = useBucket(player, Items.WATER_BUCKET);
        helper.assertTrue(placeBlocked == InteractionResult.FAIL, "a vanilla water bucket should refuse to place");
        *///?}
        helper.assertFalse(
                helper.getLevel().getBlockState(helper.absolutePos(placedAt)).is(Blocks.WATER),
                "locked water should not be placed");
        helper.setBlock(target, Blocks.WATER.defaultBlockState());
        //? if <26 {
        InteractionResultHolder<ItemStack> blocked = useBucket(player, Items.BUCKET);
        helper.assertTrue(blocked.getResult() == InteractionResult.FAIL, "a vanilla bucket should refuse locked water");
        //?} else {
        /*InteractionResult blocked = useBucket(player, Items.BUCKET);
        helper.assertTrue(blocked == InteractionResult.FAIL, "a vanilla bucket should refuse locked water");
        *///?}
        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(target)).is(Blocks.WATER), "locked water should stay");
        E2eSupport.grant(player, E2eStages.WATER_TRANSFER);
        //? if <26 {
        InteractionResultHolder<ItemStack> unlocked = useBucket(player, Items.BUCKET);
        helper.assertTrue(unlocked.getResult().consumesAction(), "an unlocked vanilla bucket should pick up water");
        //?} else {
        /*InteractionResult unlocked = useBucket(player, Items.BUCKET);
        helper.assertTrue(unlocked.consumesAction(), "an unlocked vanilla bucket should pick up water");
        *///?}
        helper.assertFalse(
                helper.getLevel().getBlockState(helper.absolutePos(target)).is(Blocks.WATER),
                "unlocked pickup should remove the source");
        helper.setBlock(target, Blocks.STONE.defaultBlockState());
        //? if <26 {
        InteractionResultHolder<ItemStack> placed = useBucket(player, Items.WATER_BUCKET);
        helper.assertTrue(placed.getResult().consumesAction(), "an unlocked water bucket should place");
        //?} else {
        /*InteractionResult placed = useBucket(player, Items.WATER_BUCKET);
        helper.assertTrue(placed.consumesAction(), "an unlocked water bucket should place");
        *///?}
        helper.assertTrue(
                helper.getLevel().getBlockState(helper.absolutePos(placedAt)).is(Blocks.WATER),
                "unlocked place should leave a source");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void vanillaLava_placeAndPickupAllowed(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        BlockPos lava = new BlockPos(2, 2, 4);
        BlockPos placedAt = new BlockPos(2, 2, 3);
        helper.setBlock(lava, Blocks.LAVA.defaultBlockState());
        //? if <26 {
        InteractionResultHolder<ItemStack> picked = useBucket(player, Items.BUCKET);
        helper.assertTrue(picked.getResult().consumesAction(), "lava pickup stays allowed when preventTransfer is off");
        //?} else {
        /*InteractionResult picked = useBucket(player, Items.BUCKET);
        helper.assertTrue(picked.consumesAction(), "lava pickup stays allowed when preventTransfer is off");
        *///?}
        helper.assertFalse(
                helper.getLevel().getBlockState(helper.absolutePos(lava)).is(Blocks.LAVA),
                "lava pickup should remove the source");
        helper.setBlock(lava, Blocks.STONE.defaultBlockState());
        //? if <26 {
        InteractionResultHolder<ItemStack> placed = useBucket(player, Items.LAVA_BUCKET);
        helper.assertTrue(placed.getResult().consumesAction(), "lava place stays allowed when preventTransfer is off");
        //?} else {
        /*InteractionResult placed = useBucket(player, Items.LAVA_BUCKET);
        helper.assertTrue(placed.consumesAction(), "lava place stays allowed when preventTransfer is off");
        *///?}
        helper.assertTrue(
                helper.getLevel().getBlockState(helper.absolutePos(placedAt)).is(Blocks.LAVA),
                "lava place should leave a source in front of the clicked block");
        helper.succeed();
    }

    /** The joined player stands at relative (2, 1, 2) looking +Z, so a source at (2, 2, 4) is at eye height. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void waterCauldron_blockedUntilStage(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        BlockPos cauldron = new BlockPos(2, 2, 3);
        BlockState full = Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3);

        helper.setBlock(cauldron, full);
        helper.assertFalse(useOnBlock(helper, player, Items.BUCKET, cauldron).consumesAction(),
                "an empty bucket should not take locked water from a cauldron");
        helper.assertTrue(helper.getBlockState(cauldron).is(Blocks.WATER_CAULDRON), "the cauldron should keep its water");
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "the bucket should stay empty");

        helper.setBlock(cauldron, Blocks.CAULDRON.defaultBlockState());
        helper.assertFalse(useOnBlock(helper, player, Items.WATER_BUCKET, cauldron).consumesAction(),
                "a water bucket should not empty locked water into a cauldron");
        helper.assertTrue(helper.getBlockState(cauldron).is(Blocks.CAULDRON), "the cauldron should stay empty");

        E2eSupport.grant(player, E2eStages.WATER_TRANSFER);
        helper.assertTrue(useOnBlock(helper, player, Items.WATER_BUCKET, cauldron).consumesAction(),
                "an unlocked water bucket should fill the cauldron");
        helper.assertTrue(helper.getBlockState(cauldron).is(Blocks.WATER_CAULDRON), "the cauldron should now hold water");
        helper.assertTrue(useOnBlock(helper, player, Items.BUCKET, cauldron).consumesAction(),
                "an unlocked bucket should take the water back");
        helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), "the bucket should now be full");
        helper.succeed();
    }

    private static InteractionResult useOnBlock(GameTestHelper helper, ServerPlayer player, Item item, BlockPos relative) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        BlockPos pos = helper.absolutePos(relative);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        return player.gameMode.useItemOn(
                player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    //? if <26 {
    private static InteractionResultHolder<ItemStack> useBucket(ServerPlayer player, Item item) {
    //?} else {
    /*private static InteractionResult useBucket(ServerPlayer player, Item item) {
    *///?}
        player.setYRot(0.0F);
        player.setXRot(0.0F);
        player.setYHeadRot(0.0F);
        ItemStack stack = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        //? if <26 {
        InteractionResultHolder<ItemStack> result = stack.getItem().use(player.level(), player, InteractionHand.MAIN_HAND);
        player.setItemInHand(InteractionHand.MAIN_HAND, result.getObject());
        return result;
        //?} else {
        /*return stack.getItem().use(player.level(), player, InteractionHand.MAIN_HAND);
        *///?}
    }

    private static ItemStack[] spyglassGrid() {
        ItemStack shard = new ItemStack(Items.AMETHYST_SHARD);
        ItemStack copper = new ItemStack(Items.COPPER_INGOT);
        ItemStack[] grid = new ItemStack[9];
        grid[0] = shard;
        grid[3] = copper;
        grid[6] = copper;
        return grid;
    }
}
