package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.e2e.ForeignCraftingMenu;
import com.gabinx.chapters.e2e.ForeignCraftingMenu.Order;
import com.gabinx.chapters.event.CraftingHandler;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A recipe that is locked alone, in the crafting table of another mod. Chapters can only undo that craft, and the player
 * may never end with more than they had: seven sticks make three ladders.
 */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class ForeignGridGameTests {
    private static final int CRAFTS = 5;

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void shiftClick_mergedBeforeTheEvent_isUndone(GameTestHelper helper) {
        ServerPlayer player = prepare(helper);
        E2eSupport.give(player, Items.LADDER, 10);
        ForeignCraftingMenu menu = ladders(player, Order.MERGE_THEN_ANNOUNCE);
        click(menu, player, ClickType.QUICK_MOVE);
        expect(helper, player, menu, 10, CRAFTS);
        helper.succeed();
    }

    /** The slot of the game, which says for whom it crafts and with which grid: nothing starts at all. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void slotOfTheGame_isRefusedBeforeTheCraft(GameTestHelper helper) {
        ServerPlayer player = prepare(helper);
        ForeignCraftingMenu menu = ladders(player, Order.SLOT_OF_THE_GAME);
        for (ClickType type : new ClickType[] {ClickType.QUICK_MOVE, ClickType.PICKUP, ClickType.SWAP, ClickType.THROW}) {
            click(menu, player, type);
            helper.assertTrue(menu.getCarried().isEmpty() && menu.crafts() == 0, type + " should craft nothing");
            expect(helper, player, menu, 0, CRAFTS);
        }
        E2eSupport.grant(player, E2eStages.RECIPE_LADDER);
        click(menu, player, ClickType.QUICK_MOVE);
        helper.assertTrue(E2eSupport.count(player, Items.LADDER) == 3 * CRAFTS && menu.grid().isEmpty(), "all ladders");
        helper.succeed();
    }

    /** Here the menu shows the next result at once, so one click goes on for as long as there are ingredients. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void shiftClick_mergedAfterTheEvent_givesNothing(GameTestHelper helper) {
        ServerPlayer player = prepare(helper);
        E2eSupport.give(player, Items.LADDER, 10);
        ForeignCraftingMenu menu = ladders(player, Order.ANNOUNCE_THEN_MERGE);
        click(menu, player, ClickType.QUICK_MOVE);
        helper.assertTrue(E2eSupport.count(player, Items.LADDER) == 10, "no ladder more, nor less");
        helper.assertTrue(menu.crafts() == CRAFTS, "a click should end with the ingredients");
        helper.succeed();
    }

    /** Nothing that Chapters can see tells it that these ladders come. Then the ingredients have to be gone. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void shiftClick_ofACopy_neverGivesBoth(GameTestHelper helper) {
        ServerPlayer player = prepare(helper);
        ForeignCraftingMenu menu = ladders(player, Order.ANNOUNCE_A_COPY_THEN_MERGE);
        click(menu, player, ClickType.QUICK_MOVE);
        int made = E2eSupport.count(player, Items.LADDER) / 3;
        helper.assertTrue(menu.grid().getItem(0).getCount() <= CRAFTS - made,
                made + " crafts should not leave " + menu.grid().getItem(0).getCount() + " sticks in a slot");
        helper.succeed();
    }

    /** Room for two of the three: the game drops the third one after the craft. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void shiftClick_withRoomForAPart_isUndone(GameTestHelper helper) {
        ServerPlayer player = prepare(helper);
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        }
        player.getInventory().setItem(4, new ItemStack(Items.LADDER, 62));
        ForeignCraftingMenu menu = ladders(player, Order.MERGE_THEN_ANNOUNCE);
        click(menu, player, ClickType.QUICK_MOVE);
        expect(helper, player, menu, 62, CRAFTS);
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(4),
                dropped -> dropped.getItem().is(Items.LADDER)).isEmpty(), "no ladder should lie on the ground");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void normalClick_isUndone(GameTestHelper helper) {
        ServerPlayer player = prepare(helper);
        ForeignCraftingMenu menu = ladders(player, Order.MERGE_THEN_ANNOUNCE);
        click(menu, player, ClickType.PICKUP);
        helper.assertTrue(menu.getCarried().isEmpty(), "the cursor should be empty");
        expect(helper, player, menu, 0, CRAFTS);

        // The game adds the output to an equal stack on the cursor before it tells anybody.
        menu.setCarried(new ItemStack(Items.LADDER, 7));
        click(menu, player, ClickType.PICKUP);
        helper.assertTrue(menu.getCarried().is(Items.LADDER) && menu.getCarried().getCount() == 7,
                "the cursor should hold what it held, was " + menu.getCarried());
        expect(helper, player, menu, 0, CRAFTS);

        click(menu, player, ClickType.SWAP);
        expect(helper, player, menu, 0, CRAFTS);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void unlocked_craftsAll(GameTestHelper helper) {
        ServerPlayer player = prepare(helper);
        E2eSupport.grant(player, E2eStages.RECIPE_LADDER);
        ForeignCraftingMenu menu = ladders(player, Order.MERGE_THEN_ANNOUNCE);
        click(menu, player, ClickType.QUICK_MOVE);
        helper.assertTrue(E2eSupport.count(player, Items.LADDER) == 3 * CRAFTS && menu.grid().isEmpty(), "all ladders");
        helper.succeed();
    }

    private static ServerPlayer prepare(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        return E2ePlayers.join(helper).player();
    }

    private static ForeignCraftingMenu ladders(ServerPlayer player, Order order) {
        ItemStack[] sticks = new ItemStack[9];
        for (int slot : new int[] {0, 2, 3, 4, 5, 6, 8}) {
            sticks[slot] = new ItemStack(Items.STICK, CRAFTS);
        }
        return ForeignCraftingMenu.open(player, order, sticks);
    }

    private static void click(ForeignCraftingMenu menu, ServerPlayer player, ClickType type) {
        menu.clicked(0, 0, type, player);
        CraftingHandler.onServerTick(new ServerTickEvent.Post(() -> true, player.level().getServer()));
    }

    private static void expect(GameTestHelper helper, ServerPlayer player, ForeignCraftingMenu menu, int ladders, int sticks) {
        Item output = Items.LADDER;
        helper.assertTrue(E2eSupport.count(player, output) == ladders,
                "should have " + ladders + " ladders, has " + E2eSupport.count(player, output));
        for (int slot : new int[] {0, 2, 3, 4, 5, 6, 8}) {
            helper.assertTrue(menu.grid().getItem(slot).getCount() == sticks,
                    "slot " + slot + " should have " + sticks + " sticks, has " + menu.grid().getItem(slot).getCount());
        }
    }
}
