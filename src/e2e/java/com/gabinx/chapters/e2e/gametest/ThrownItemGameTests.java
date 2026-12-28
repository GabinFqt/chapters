package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.function.Consumer;

/** What a lock throws out must reach its owner in the end: no machine takes it and the void does not eat it. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class ThrownItemGameTests {
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void hopper_leavesWhatALockThrewOut(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        helper.getLevel().setBlock(pos, Blocks.HOPPER.defaultBlockState(), 3);
        HopperBlockEntity hopper = (HopperBlockEntity) helper.getLevel().getBlockEntity(pos);

        ItemEntity kept = throwOut(helper, player, 3);
        helper.assertFalse(HopperBlockEntity.addItem(hopper, kept), "a hopper should not take the stack");
        helper.assertTrue(kept.isAlive() && kept.getItem().getCount() == 3 && hopper.isEmpty(), "and it should stay whole");

        ItemEntity ordinary = new ItemEntity(helper.getLevel(), pos.getX(), pos.getY() + 1, pos.getZ(), new ItemStack(Items.STICK));
        helper.assertTrue(HopperBlockEntity.addItem(hopper, ordinary), "a hopper should take any other stack");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void fallenIntoTheVoid_comesBackWithTheStage(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ItemEntity kept = throwOut(helper, player, 3);
        kept.setPos(kept.getX(), helper.getLevel().getMinBuildHeight() - 100, kept.getZ());
        kept.tick();
        helper.assertTrue(kept.isRemoved(), "the void should remove the entity");
        E2eSupport.settle(player);
        helper.assertTrue(E2eSupport.count(player, Items.PRISMARINE_SHARD) == 0, "still locked, so not given back yet");
        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        helper.assertTrue(E2eSupport.count(player, Items.PRISMARINE_SHARD) == 3, "the stage should bring the stack back");
        E2eSupport.revoke(player, E2eStages.FULL_PRISMARINE);
        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        helper.assertTrue(E2eSupport.count(player, Items.PRISMARINE_SHARD) == 0, "and only once: this time it lies on the ground");
        helper.succeed();
    }

    /** A backpack that picks items up acts in the pickup event and looks at nothing but the delay. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void refusedPickup_showsADelayToOtherMods(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        int[] delaySeen = {-1};
        Consumer<ItemEntityPickupEvent.Pre> backpack = (ItemEntityPickupEvent.Pre event) -> {
            if (event.getPlayer() == player) {
                delaySeen[0] = event.getItemEntity().hasPickUpDelay() ? 1 : 0;
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, ItemEntityPickupEvent.Pre.class, backpack);
        try {
            ItemEntity offered = E2eSupport.offerPickup(helper, player, Items.PRISMARINE_SHARD);
            helper.assertTrue(offered.isAlive() && delaySeen[0] == 1, "another mod should see a delay on a locked item");
            helper.assertFalse(offered.hasPickUpDelay(), "the delay should be gone after the event");
            E2eSupport.offerPickup(helper, player, Items.STICK);
            helper.assertTrue(delaySeen[0] == 0, "an item without a lock should have no delay");
        } finally {
            NeoForge.EVENT_BUS.unregister(backpack);
        }
        helper.succeed();
    }

    private static ItemEntity throwOut(GameTestHelper helper, ServerPlayer player, int amount) {
        Item item = Items.PRISMARINE_SHARD;
        E2eSupport.give(player, item, amount);
        E2eSupport.settle(player);
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(player.blockPosition()).inflate(3)).stream()
                .filter(entity -> entity.getItem().is(item) && player.getUUID().equals(entity.getTarget()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("the lock should have thrown the stack out"));
    }
}
