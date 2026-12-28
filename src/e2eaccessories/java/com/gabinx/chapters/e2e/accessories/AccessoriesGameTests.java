package com.gabinx.chapters.e2e.accessories;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import io.wispforest.accessories.api.AccessoriesAPI;
import io.wispforest.accessories.api.AccessoriesCapability;
import io.wispforest.accessories.api.slot.SlotReference;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Slots of Accessories. The ring slot takes a prismarine shard (locked), a honey bottle (may be held, not used) and a stick. */
@GameTestHolder("chapters_accessories")
@PrefixGameTestTemplate(false)
public class AccessoriesGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void lockedItem_doesNotFitInASlot(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        helper.assertTrue(fits(player, Items.STICK), "an item without a lock should fit");
        helper.assertFalse(fits(player, Items.PRISMARINE_SHARD), "a locked item should not fit");
        helper.assertFalse(fits(player, Items.HONEY_BOTTLE), "an item that may not be used should not fit");
        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        E2eSupport.grant(player, E2eStages.USE);
        helper.assertTrue(fits(player, Items.PRISMARINE_SHARD) && fits(player, Items.HONEY_BOTTLE), "the stages should open both");
        helper.succeed();
    }

    /** A command or a mod can fill a slot without asking. Accessories tells about it on its next tick. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void wornLockedItem_isTakenOff(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        E2eSupport.settle(player);
        Container ring = ring(player);

        ring.setItem(0, new ItemStack(Items.PRISMARINE_SHARD));
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(player));
        helper.assertTrue(ring.getItem(0).isEmpty(), "a locked item should leave the slot");
        helper.assertTrue(E2eSupport.count(player, Items.PRISMARINE_SHARD) == 0, "and not land in the inventory");

        ring.setItem(0, new ItemStack(Items.HONEY_BOTTLE));
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(player));
        helper.assertTrue(ring.getItem(0).isEmpty() && E2eSupport.count(player, Items.HONEY_BOTTLE) == 1,
                "an item that may be held but not used should move to the inventory");

        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        ring.setItem(0, new ItemStack(Items.PRISMARINE_SHARD));
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(player));
        helper.assertFalse(ring.getItem(0).isEmpty(), "an unlocked item should stay");
        E2eSupport.revoke(player, E2eStages.FULL_PRISMARINE);
        helper.assertTrue(ring.getItem(0).isEmpty(), "losing the stage should empty the slot at once");
        helper.succeed();
    }

    private static Container ring(ServerPlayer player) {
        return AccessoriesCapability.get(player).getContainers().get("ring").getAccessories();
    }

    private static boolean fits(ServerPlayer player, Item item) {
        return AccessoriesAPI.canInsertIntoSlot(new ItemStack(item), SlotReference.of(player, "ring", 0));
    }
}
