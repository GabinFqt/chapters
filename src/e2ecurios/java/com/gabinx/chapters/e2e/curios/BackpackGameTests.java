package com.gabinx.chapters.e2e.curios;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems;

/** A real backpack: it keeps its content outside the item, and does not say when that changes. */
@GameTestHolder("chapters_curios")
@PrefixGameTestTemplate(false)
public class BackpackGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void backpack_isCheckedWhenAScreenCloses(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        E2eSupport.settle(player);
        ItemStack backpack = backpack();
        player.getInventory().setItem(9, backpack);
        put(backpack, new ItemStack(Items.PRISMARINE_SHARD, 40));
        put(backpack, new ItemStack(Items.STICK, 7));
        closeScreen(player);
        helper.assertTrue(count(backpack, Items.PRISMARINE_SHARD) == 0, "closing a screen should empty it of what is locked");
        helper.assertTrue(count(backpack, Items.STICK) == 7, "and of nothing else");
        helper.assertTrue(thrown(helper, player) == 40, "the locked stack should wait on the ground");
        helper.succeed();
    }

    /** Worn on the back, where the stage goes while it is closed. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void wornBackpack_isCheckedWhenAStageIsLost(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        E2eSupport.settle(player);
        ItemStack backpack = backpack();
        CuriosGameTests.slots(player, "back").setStackInSlot(0, backpack);
        put(backpack, new ItemStack(Items.PRISMARINE_SHARD, 40));
        closeScreen(player);
        helper.assertTrue(count(backpack, Items.PRISMARINE_SHARD) == 40, "an unlocked stack should stay");
        E2eSupport.revoke(player, E2eStages.FULL_PRISMARINE);
        helper.assertTrue(count(backpack, Items.PRISMARINE_SHARD) == 0, "losing the stage should empty it");
        helper.succeed();
    }

    /** The pickup upgrade takes the item inside the pickup event, whatever the event says. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void pickupUpgrade_leavesALockedItem(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        ItemStack backpack = backpack();
        BackpackWrapper.fromStack(backpack).getUpgradeHandler().setStackInSlot(0, new ItemStack(ModItems.PICKUP_UPGRADE.get()));
        player.getInventory().setItem(9, backpack);
        ItemEntity offered = E2eSupport.offerPickup(helper, player, Items.PRISMARINE_SHARD);
        helper.assertTrue(offered.isAlive() && offered.getItem().getCount() == 1 && count(backpack, Items.PRISMARINE_SHARD) == 0,
                "the backpack should leave a locked item on the ground");
        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        E2eSupport.offerPickup(helper, player, Items.PRISMARINE_SHARD);
        helper.assertTrue(count(backpack, Items.PRISMARINE_SHARD) == 1, "with the stage it should take the item");
        helper.succeed();
    }

    private static ItemStack backpack() {
        ItemStack backpack = new ItemStack(ModItems.BACKPACK.get());
        // Opening one for the first time does this.
        BackpackWrapper.fromStack(backpack).getContentsUuid().orElseGet(() -> {
            java.util.UUID id = java.util.UUID.randomUUID();
            BackpackWrapper.fromStack(backpack).setContentsUuid(id);
            return id;
        });
        return backpack;
    }

    private static void closeScreen(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new PlayerContainerEvent.Close(player, player.containerMenu));
    }

    private static void put(ItemStack backpack, ItemStack stack) {
        var inventory = BackpackWrapper.fromStack(backpack).getInventoryHandler();
        //? if <26 {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
        //?} else {
        /*for (int slot = 0; slot < inventory.size(); slot++) {
        *///?}
            if (inventory.getStackInSlot(slot).isEmpty()) {
                inventory.setStackInSlot(slot, stack);
                return;
            }
        }
    }

    private static int count(ItemStack backpack, Item item) {
        var inventory = BackpackWrapper.fromStack(backpack).getInventoryHandler();
        int count = 0;
        //? if <26 {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
        //?} else {
        /*for (int slot = 0; slot < inventory.size(); slot++) {
        *///?}
            count += inventory.getStackInSlot(slot).is(item) ? inventory.getStackInSlot(slot).getCount() : 0;
        }
        return count;
    }

    private static int thrown(GameTestHelper helper, ServerPlayer player) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3)).stream()
                .filter(entity -> entity.getItem().is(Items.PRISMARINE_SHARD) && player.getUUID().equals(entity.getTarget()))
                .mapToInt(entity -> entity.getItem().getCount())
                .sum();
    }
}
