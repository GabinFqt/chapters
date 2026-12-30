package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.Consumer;

//? if <26 {
import net.minecraft.nbt.CompoundTag;
//?} else {
/*import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
*///?}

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

    /** A script that gives a locked item to a player who walks away from what the lock has thrown out before. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void waitingStacks_haveALimitForEachPlayer(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        // Higher up, over the same loaded chunk: too far for the limit around one place.
        for (int place = 0; place < 2; place++) {
            for (int time = 0; time < 3; time++) {
                fillWith(player, Items.PRISMARINE_SHARD);
                E2eSupport.settle(player);
            }
            player.setPos(player.getX(), player.getY() + 60, player.getZ());
        }
        List<ItemEntity> waiting = waitingFor(helper, player);
        helper.assertTrue(waiting.size() == 128, "128 stacks should wait for one player, found " + waiting.size());

        // One that goes makes room for another.
        waiting.getFirst().discard();
        E2eSupport.give(player, Items.PRISMARINE_SHARD, 64);
        E2eSupport.settle(player);
        helper.assertTrue(waitingFor(helper, player).size() == 128, "a stack that is gone should make room");

        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        helper.assertTrue(E2eSupport.count(player, Items.PRISMARINE_SHARD) == 36 * 64,
                "the world should have kept what was thrown out beyond the limit");
        waitingFor(helper, player).forEach(ItemEntity::discard);
        helper.succeed();
    }

    /**
     * Stacks can go without a word, with a region file that somebody deletes for one. They must not take the place of
     * others for ever, and one that comes back with its chunk counts again. Own batch: it moves the clock of the world.
     */
    @GameTest(template = "empty", batch = "chapterslostwaiting", timeoutTicks = 40)
    public static void waitingStacksThatAreLost_makeRoomInTheEnd(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        for (int place = 0; place < 2; place++) {
            for (int time = 0; time < 3; time++) {
                fillWith(player, Items.PRISMARINE_SHARD);
                E2eSupport.settle(player);
            }
            player.setPos(player.getX(), player.getY() + 60, player.getZ());
        }
        List<ItemEntity> lost = waitingFor(helper, player);
        helper.assertTrue(lost.size() == 128, "128 stacks should wait, found " + lost.size());
        // As when their chunk unloads: they are not destroyed, and nobody knows whether they still exist.
        lost.forEach(entity -> entity.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK));
        helper.assertTrue(thrownOutNow(helper, player) == 0, "stacks of an unloaded chunk should still count");

        PrimaryLevelData clock = (PrimaryLevelData) helper.getLevel().getServer().getWorldData().overworldData();
        long now = clock.getGameTime();
        clock.setGameTime(now + 2 * 24 * 60 * 60 * 20);
        try {
            helper.assertTrue(thrownOutNow(helper, player) == 1, "those that nobody has seen for so long should make room");
            for (ItemEntity entity : lost) {
                ItemEntity back = new ItemEntity(helper.getLevel(), 0, 0, 0, ItemStack.EMPTY);
                //? if <26 {
                back.load(entity.saveWithoutId(new CompoundTag()));
                //?} else {
                /*TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
                entity.saveWithoutId(saved);
                back.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved.buildResult()));
                *///?}
                helper.getLevel().addFreshEntity(back);
            }
            helper.assertTrue(thrownOutNow(helper, player) == 0, "and count again once they are back");
        } finally {
            clock.setGameTime(now);
            waitingFor(helper, player).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    /** How many more wait on the ground after the player got one more locked stack. */
    private static int thrownOutNow(GameTestHelper helper, ServerPlayer player) {
        int before = waitingFor(helper, player).size();
        E2eSupport.give(player, Items.PRISMARINE_SHARD, 64);
        E2eSupport.settle(player);
        return waitingFor(helper, player).size() - before;
    }

    /** A mod refuses the throw and the item on the ground, and fills the slot with something else. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void stackThatFitsNowhere_isKeptForItsOwner(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        fillWith(player, Items.DIRT);
        player.getInventory().setItem(0, new ItemStack(Items.PRISMARINE_SHARD, 5));
        Consumer<ItemTossEvent> refuse = (ItemTossEvent event) -> {
            event.setCanceled(true);
            player.getInventory().setItem(0, new ItemStack(Items.DIRT, 64));
        };
        Consumer<EntityJoinLevelEvent> noItems = (EntityJoinLevelEvent event) -> {
            if (event.getEntity() instanceof ItemEntity) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(refuse);
        NeoForge.EVENT_BUS.addListener(noItems);
        try {
            E2eSupport.settle(player);
        } finally {
            NeoForge.EVENT_BUS.unregister(noItems);
            NeoForge.EVENT_BUS.unregister(refuse);
        }
        player.getInventory().setItem(1, ItemStack.EMPTY);
        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        helper.assertTrue(E2eSupport.count(player, Items.PRISMARINE_SHARD) == 5, "the stack should not be lost");
        helper.succeed();
    }

    /** A mod cancels the toss because it takes the stack itself, to a place that Chapters cannot see. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void throwThatAnotherModTakesOver_isNotDoubled(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        SimpleContainer elsewhere = new SimpleContainer(1);
        Consumer<ItemTossEvent> takeOver = (ItemTossEvent event) -> {
            event.setCanceled(true);
            elsewhere.setItem(0, event.getEntity().getItem().copy());
        };
        E2eSupport.give(player, Items.PRISMARINE_SHARD, 5);
        NeoForge.EVENT_BUS.addListener(takeOver);
        try {
            E2eSupport.settle(player);
        } finally {
            NeoForge.EVENT_BUS.unregister(takeOver);
        }
        int all = elsewhere.getItem(0).getCount() + shardsOf(helper, player);
        helper.assertTrue(all == 5, "there were 5 shards, and now there are " + all);
        helper.succeed();
    }

    /** Nobody minds the toss, but the item may not enter the world. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void stackThatMayNotEnterTheWorld_isNotLost(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        Consumer<EntityJoinLevelEvent> noItems = (EntityJoinLevelEvent event) -> {
            if (event.getEntity() instanceof ItemEntity) {
                event.setCanceled(true);
            }
        };
        E2eSupport.give(player, Items.PRISMARINE_SHARD, 5);
        NeoForge.EVENT_BUS.addListener(noItems);
        try {
            E2eSupport.settle(player);
        } finally {
            NeoForge.EVENT_BUS.unregister(noItems);
        }
        int all = shardsOf(helper, player);
        helper.assertTrue(all == 5, "there were 5 shards, and now there are " + all);
        helper.succeed();
    }

    /** What was kept is given back to a full inventory, and another mod cancels every toss. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void stackGivenBack_isNotLostWhenTheTossIsRefused(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ItemEntity kept = throwOut(helper, player, 5);
        kept.setPos(kept.getX(), helper.getLevel().getMinBuildHeight() - 100, kept.getZ());
        kept.tick();
        fillWith(player, Items.DIRT);
        Consumer<ItemTossEvent> refuse = (ItemTossEvent event) -> event.setCanceled(true);
        NeoForge.EVENT_BUS.addListener(refuse);
        try {
            E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        } finally {
            NeoForge.EVENT_BUS.unregister(refuse);
        }
        int all = E2eSupport.count(player, Items.PRISMARINE_SHARD) + helper.getLevel()
                .getEntitiesOfClass(ItemEntity.class, new AABB(player.blockPosition()).inflate(3)).stream()
                .filter(entity -> entity.getItem().is(Items.PRISMARINE_SHARD)).mapToInt(entity -> entity.getItem().getCount()).sum();
        helper.assertTrue(all == 5, "there were 5 shards, and now there are " + all);
        helper.succeed();
    }

    /** On the ground around the player and in their inventory, with what is kept for them, which the stage gives back. */
    private static int shardsOf(GameTestHelper helper, ServerPlayer player) {
        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        return E2eSupport.count(player, Items.PRISMARINE_SHARD)
                + waitingFor(helper, player).stream().mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    private static void fillWith(ServerPlayer player, Item item) {
        //? if <26 {
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
        //?} else {
        /*for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
        *///?}
            player.getInventory().setItem(slot, new ItemStack(item, 64));
        }
    }

    private static List<ItemEntity> waitingFor(GameTestHelper helper, ServerPlayer player) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(player.blockPosition()).inflate(8, 400, 8)).stream()
                .filter(entity -> player.getUUID().equals(entity.getTarget()))
                .toList();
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
