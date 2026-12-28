package com.gabinx.chapters.e2e.create;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eSupport;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.function.BooleanSupplier;
import java.util.function.UnaryOperator;

/** Turning machines of Create, and the course of a test: refused, untouched, then made with the stage. */
final class CreateFixtures {
    static final ResourceLocation MACHINES = ResourceLocation.fromNamespaceAndPath("chapters_create", "machines");
    static final int SPEED = 256;

    private CreateFixtures() {
    }

    static ServerPlayer join(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        return E2ePlayers.join(helper, false).player();
    }

    static Block block(String path) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("create", path)).orElseThrow();
    }

    static Item item(String path) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("create", path)).orElseThrow();
    }

    /** Placed by the player, then turned before it runs for the first time. The stone it was placed on goes away. */
    @SuppressWarnings("unchecked")
    static <T extends BlockEntity> T place(
            GameTestHelper helper, ServerPlayer player, String machine, BlockPos pos, UnaryOperator<BlockState> turn) {
        BlockPos at = E2eSupport.placeAs(helper, player, item(machine), pos);
        helper.setBlock(pos.below(), Blocks.AIR);
        helper.getLevel().setBlock(at, turn.apply(helper.getLevel().getBlockState(at)), Block.UPDATE_ALL);
        return (T) helper.getLevel().getBlockEntity(at);
    }

    static void motor(GameTestHelper helper, BlockPos pos, Direction shaft, int speed) {
        helper.setBlock(pos, block("creative_motor").defaultBlockState().setValue(BlockStateProperties.FACING, shaft));
        CreativeMotorBlockEntity motor = helper.getBlockEntity(pos);
        motor.generatedSpeed.setValue(speed);
    }

    static ItemStack insert(GameTestHelper helper, BlockPos pos, Direction side, ItemStack stack) {
        return ItemHandlerHelper.insertItem(items(helper, pos, side), stack, false);
    }

    /** Empties the block first, so that the same kind of item is a new one for the machine. */
    static void feed(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        IItemHandler items = items(helper, pos, Direction.UP);
        for (int slot = 0; slot < items.getSlots(); slot++) {
            items.extractItem(slot, 64, false);
        }
        helper.assertTrue(ItemHandlerHelper.insertItem(items, stack, false).isEmpty(), stack + " should fit");
    }

    static IItemHandler items(GameTestHelper helper, BlockPos pos, Direction side) {
        return helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), side);
    }

    static int count(GameTestHelper helper, BlockPos pos, Item item) {
        IItemHandler items = items(helper, pos, Direction.UP);
        int found = 0;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            found += items.getStackInSlot(slot).is(item) ? items.getStackInSlot(slot).getCount() : 0;
        }
        return found;
    }

    /** What lies around, for the machines that throw their results out. */
    static int dropped(GameTestHelper helper, Item item) {
        AABB test = new AABB(helper.absolutePos(new BlockPos(4, 2, 4))).inflate(5);
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, test, entity -> entity.getItem().is(item)).stream()
                .mapToInt(entity -> entity.getItem().getCount())
                .sum();
    }

    /**
     * Feeds the machine, and expects nothing after {@code ticks}. Then gives the stage and feeds it again: that it is done
     * within the same time shows that the first wait was long enough.
     */
    static void refusedThenMade(
            GameTestHelper helper, ServerPlayer owner, int ticks, Runnable feed, Runnable untouched, BooleanSupplier made) {
        long[] fedAt = new long[1];
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(feed)
                .thenIdle(ticks)
                .thenExecute(() -> {
                    helper.assertFalse(made.getAsBoolean(), "nothing should be made without the stage");
                    untouched.run();
                    E2eSupport.grant(owner, MACHINES);
                    feed.run();
                    fedAt[0] = helper.getTick();
                })
                .thenWaitUntil(() -> helper.assertTrue(made.getAsBoolean(), "the stage should open the recipe"))
                .thenExecute(() -> helper.assertTrue(
                        helper.getTick() - fedAt[0] <= ticks, "took " + (helper.getTick() - fedAt[0]) + " ticks"))
                .thenSucceed();
    }
}
