package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

//? if >=26 {
/*import net.minecraft.world.item.ItemStackTemplate;
*///?}

/** Locked items inside what a player carries. src/e2ecurios does the same with real backpacks. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class CarriedContainerGameTests {
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void shulkerBox_losesOnlyWhatIsLocked(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        E2eSupport.settle(player);
        player.getInventory().setItem(9, box(new ItemStack(Items.PRISMARINE_SHARD, 40), new ItemStack(Items.STICK, 7)));
        E2eSupport.settle(player);

        List<ItemStack> left = contents(player.getInventory().getItem(9));
        helper.assertTrue(left.size() == 1 && left.getFirst().is(Items.STICK) && left.getFirst().getCount() == 7,
                "only the sticks should stay in the box, found " + left);
        helper.assertTrue(thrown(helper, player, Items.PRISMARINE_SHARD) == 40, "the locked stack should wait on the ground");

        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        player.getInventory().setItem(9, box(new ItemStack(Items.PRISMARINE_SHARD, 40)));
        E2eSupport.settle(player);
        helper.assertTrue(contents(player.getInventory().getItem(9)).size() == 1, "an unlocked stack should stay in the box");
        // The box did not change since: only the lost stage says that it must be opened again.
        E2eSupport.revoke(player, E2eStages.FULL_PRISMARINE);
        helper.assertTrue(contents(player.getInventory().getItem(9)).isEmpty(), "losing the stage should empty the box");
        helper.succeed();
    }

    /** A bundle in a box: its content sits in two immutable components, both to be written again. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void bundleInABox_isOpenedToo(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        //? if <26 {
        bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(
                List.of(new ItemStack(Items.PRISMARINE_SHARD, 5), new ItemStack(Items.STICK, 3))));
        //?} else {
        /*bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(
                List.of(new ItemStackTemplate(Items.PRISMARINE_SHARD, 5), new ItemStackTemplate(Items.STICK, 3))));
        *///?}
        player.getInventory().setItem(9, box(bundle));
        E2eSupport.settle(player);

        ItemStack after = contents(player.getInventory().getItem(9)).getFirst();
        BundleContents left = after.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY);
        //? if <26 {
        helper.assertTrue(after.is(Items.BUNDLE) && left.size() == 1 && left.getItemUnsafe(0).is(Items.STICK),
                "the bundle should keep its sticks only");
        //?} else {
        /*helper.assertTrue(after.is(Items.BUNDLE) && left.size() == 1 && left.items().getFirst().is(Items.STICK),
                "the bundle should keep its sticks only");
        *///?}
        helper.assertTrue(thrown(helper, player, Items.PRISMARINE_SHARD) == 5, "the locked stack should wait on the ground");
        helper.succeed();
    }

    /** Two potions are one item: only the stack itself tells which of them is locked. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockOnComponents_isFollowedInsideAContainer(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        player.getInventory().setItem(9, box(
                PotionContents.createItemStack(Items.POTION, Potions.STRENGTH),
                PotionContents.createItemStack(Items.POTION, Potions.WATER)));
        E2eSupport.settle(player);

        List<ItemStack> left = contents(player.getInventory().getItem(9));
        helper.assertTrue(left.size() == 1
                        && left.getFirst().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER),
                "only the free potion should stay in the box, found " + left);
        helper.assertTrue(thrown(helper, player, Items.POTION) == 1, "the locked potion should wait on the ground");
        helper.succeed();
    }

    /** Own batch: it fills the ground. The next stack of a box waits in the world like one of the inventory. */
    @GameTest(template = "empty", batch = "chaptersfullground", timeoutTicks = 100)
    public static void fullGround_stillEmptiesTheBox(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        try {
            // Tests next to this one may have left some, and they count too.
            //? if >=26 {
            /*discardDrops(helper, player);
            *///?}
            // 128 stacks: as many as may lie there.
            throwStacks(player, 4);
            player.getInventory().setItem(9, box(new ItemStack(Items.PRISMARINE_SHARD, 40)));
            E2eSupport.settle(player);
            helper.assertTrue(contents(player.getInventory().getItem(9)).isEmpty(), "the box should be emptied");
            helper.assertTrue(thrown(helper, player, Items.PRISMARINE_SHARD) == 128 * 64, "and nothing more lie on the ground");

            // The world keeps 128 more, and the 40 are one of them. The box has the only place left after that.
            throwStacks(player, 4);
            player.getInventory().setItem(9, box(new ItemStack(Items.PRISMARINE_SHARD, 64)));
            E2eSupport.settle(player);
            helper.assertTrue(contents(player.getInventory().getItem(9)).size() == 1, "a stack without a place stays in the box");

            discardDrops(helper, player);
            E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
            int back = player.getInventory().countItem(Items.PRISMARINE_SHARD) + helper.getLevel()
                    .getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3)).stream()
                    .mapToInt(entity -> entity.getItem().getCount()).sum();
            helper.assertTrue(back == 127 * 64 + 40, "the owner should get back all that the world kept, got " + back);
        } finally {
            discardDrops(helper, player);
        }
        helper.succeed();
    }

    /** 32 locked stacks each time. */
    private static void throwStacks(ServerPlayer player, int times) {
        for (int time = 0; time < times; time++) {
            for (int slot = 0; slot < 32; slot++) {
                player.getInventory().setItem(slot, new ItemStack(Items.PRISMARINE_SHARD, 64));
            }
            E2eSupport.settle(player);
        }
    }

    private static void discardDrops(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(16)).forEach(ItemEntity::discard);
    }

    /** Own batch: it turns the option off. */
    @GameTest(template = "empty", batch = "chapterscontainers", timeoutTicks = 40)
    public static void option_leavesCarriedContainersAlone(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ChaptersConfig.CHECK_CARRIED_CONTAINERS.set(false);
        try {
            player.getInventory().setItem(9, box(new ItemStack(Items.PRISMARINE_SHARD, 40)));
            E2eSupport.settle(player);
            helper.assertTrue(contents(player.getInventory().getItem(9)).size() == 1, "the box should keep everything");
        } finally {
            ChaptersConfig.CHECK_CARRIED_CONTAINERS.set(true);
        }
        helper.succeed();
    }

    private static ItemStack box(ItemStack... stacks) {
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(stacks)));
        return box;
    }

    private static List<ItemStack> contents(ItemStack box) {
        //? if <26 {
        return box.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyStream().toList();
        //?} else {
        /*return box.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().toList();
        *///?}
    }

    private static int thrown(GameTestHelper helper, ServerPlayer player, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3)).stream()
                .filter(entity -> entity.getItem().is(item) && player.getUUID().equals(entity.getTarget()))
                .mapToInt(entity -> entity.getItem().getCount())
                .sum();
    }
}
