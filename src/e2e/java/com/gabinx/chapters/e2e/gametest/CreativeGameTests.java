package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

//? if >=26 {
/*import java.util.Set;
*///?}

/** The one rule for creative players, over every kind of lock. The use locks have their own test. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class CreativeGameTests {
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void creativePlayer_isFreeOfEveryLock(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer builder = E2ePlayers.join(helper, true).player();
        E2eSupport.give(builder, Items.PRISMARINE_SHARD, 4);
        E2eSupport.settle(builder);
        helper.assertTrue(E2eSupport.count(builder, Items.PRISMARINE_SHARD) == 4, "should keep a locked item");
        helper.assertFalse(E2eSupport.offerPickup(helper, builder, Items.PRISMARINE_SHARD).isAlive(), "should pick one up");
        helper.assertTrue(
                E2eSupport.craft(builder, E2eSupport.grid(new ItemStack(Items.BIRCH_LOG))).is(Items.BIRCH_PLANKS),
                "should craft a locked item");

        BlockPos water = new BlockPos(2, 2, 4);
        helper.setBlock(water, Blocks.WATER);
        helper.assertTrue(
                FluidUtil.tryPickUpFluid(new ItemStack(Items.BUCKET), builder, helper.getLevel(),
                        helper.absolutePos(water), Direction.UP).isSuccess(),
                "should move a locked fluid");
        helper.setBlock(water, Blocks.WATER);
        builder.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        E2eSupport.settle(builder);
        helper.assertTrue(builder.getMainHandItem().is(Items.WATER_BUCKET), "should hold a bucket of it");

        //? if <26 {
        builder.teleportTo(builder.server.getLevel(Level.END), 0.5, 80, 0.5, 0, 0);
        //?} else {
        /*builder.teleportTo(builder.level().getServer().getLevel(Level.END), 0.5, 80, 0.5, Set.of(), 0, 0, false);
        *///?}
        helper.assertTrue(builder.level().dimension() == Level.END, "should enter a locked dimension");
        E2eSupport.logOut(builder);

        // Thrown out in survival, so it waits with an endless pickup delay.
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        E2eSupport.give(player, Items.PRISMARINE_SHARD, 4);
        E2eSupport.settle(player);
        ItemEntity kept = helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3),
                entity -> player.getUUID().equals(entity.getTarget())).getFirst();
        kept.tickCount = 40;
        ServerPlayer sameInCreative = E2ePlayers.rejoinInCreative(helper, player);
        kept.playerTouch(sameInCreative);
        helper.assertTrue(E2eSupport.count(sameInCreative, Items.PRISMARINE_SHARD) == 4, "should take back what a lock threw out");
        helper.succeed();
    }
}
