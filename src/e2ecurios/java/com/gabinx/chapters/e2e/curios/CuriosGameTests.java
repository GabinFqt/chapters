package com.gabinx.chapters.e2e.curios;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

//? if >=26 {
/*import top.theillusivec4.curios.common.data.CuriosSlotResources;
*///?}

/** Curios slots. The ring slot takes a prismarine shard (locked), a honey bottle (may be held, not used) and a stick. */
@GameTestHolder("chapters_curios")
@PrefixGameTestTemplate(false)
public class CuriosGameTests {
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

    /** A command or a mod can fill a slot without asking. Curios tells about it on its next tick. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void wornLockedItem_isTakenOff(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        E2eSupport.settle(player);
        IDynamicStackHandler ring = ring(player);

        ring.setStackInSlot(0, new ItemStack(Items.PRISMARINE_SHARD));
        //? if <26 {
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(player));
        //?} else {
        /*tickCurios(player);
        *///?}
        helper.assertTrue(ring.getStackInSlot(0).isEmpty(), "a locked item should leave the slot");
        helper.assertTrue(E2eSupport.count(player, Items.PRISMARINE_SHARD) == 0, "and not land in the inventory");

        ring.setStackInSlot(0, new ItemStack(Items.HONEY_BOTTLE));
        //? if <26 {
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(player));
        //?} else {
        /*tickCurios(player);
        *///?}
        helper.assertTrue(ring.getStackInSlot(0).isEmpty() && E2eSupport.count(player, Items.HONEY_BOTTLE) == 1,
                "an item that may be held but not used should move to the inventory");

        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        ring.setStackInSlot(0, new ItemStack(Items.PRISMARINE_SHARD));
        //? if <26 {
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(player));
        //?} else {
        /*tickCurios(player);
        *///?}
        helper.assertFalse(ring.getStackInSlot(0).isEmpty(), "an unlocked item should stay");
        E2eSupport.revoke(player, E2eStages.FULL_PRISMARINE);
        helper.assertTrue(ring.getStackInSlot(0).isEmpty(), "losing the stage should empty the slot at once");
        helper.succeed();
    //? if >=26 {
    /*}

    /^*
     * On a server that is not a dedicated one, Curios waits until the player's own game has its slots. A game test server
     * has no such game.
     ^/
    private static void tickCurios(ServerPlayer player) {
        CuriosSlotResources.CLIENT = CuriosSlotResources.SERVER;
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(player));
    *///?}
    }

    static IDynamicStackHandler slots(ServerPlayer player, String type) {
        return CuriosApi.getCuriosInventory(player).orElseThrow().getCurios().get(type).getStacks();
    }

    private static IDynamicStackHandler ring(ServerPlayer player) {
        return slots(player, "ring");
    }

    private static boolean fits(ServerPlayer player, Item item) {
        return ring(player).isItemValid(0, new ItemStack(item));
    }
}
