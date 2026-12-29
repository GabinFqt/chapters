package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * Real menu clicks, the 2x2 inventory grid, a second recipe for a locked recipe id, and a tag-locked output.
 */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class CraftGameTests {
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedResult_pickupClearsCursor(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        E2eSupport.grant(player, E2eStages.PLANKS);
        CraftingMenu menu = E2eSupport.openCraftingTable(player, E2eSupport.grid(new ItemStack(Items.BIRCH_LOG)));
        helper.assertTrue(menu.getSlot(0).getItem().is(Items.BIRCH_PLANKS), "birch planks should show while unlocked");
        E2eSupport.revoke(player, E2eStages.PLANKS);
        E2eSupport.takeResult(menu, player, ClickType.PICKUP);
        helper.assertTrue(menu.getCarried().isEmpty(), "a locked result must not stay on the cursor");
        helper.assertTrue(E2eSupport.count(player, Items.BIRCH_PLANKS) == 0, "a locked result must not enter the inventory");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedResult_quickMoveDoesNotEnterInventory(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        E2eSupport.grant(player, E2eStages.PLANKS);
        CraftingMenu menu = E2eSupport.openCraftingTable(player, E2eSupport.grid(new ItemStack(Items.BIRCH_LOG)));
        helper.assertTrue(menu.getSlot(0).getItem().is(Items.BIRCH_PLANKS), "birch planks should show while unlocked");
        E2eSupport.revoke(player, E2eStages.PLANKS);
        E2eSupport.takeResult(menu, player, ClickType.QUICK_MOVE);
        helper.assertTrue(E2eSupport.count(player, Items.BIRCH_PLANKS) == 0, "shift-click must not keep locked planks");
        helper.assertTrue(menu.getCarried().isEmpty(), "shift-click must not leave locked planks on the cursor");
        helper.succeed();
    }

    /** Only the recipe is locked here, so the player may own a spyglass, and no click may cost them that one. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void staleResult_isRefusedAndCostsNothing(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        E2eSupport.give(player, Items.SPYGLASS, 1);
        E2eSupport.grant(player, E2eStages.RECIPE_SPYGLASS);
        CraftingMenu menu = E2eSupport.openCraftingTable(player, spyglassGrid());
        E2eSupport.revoke(player, E2eStages.RECIPE_SPYGLASS);
        helper.assertTrue(menu.getSlot(0).getItem().is(Items.SPYGLASS), "the result should still show");
        for (ClickType type : List.of(ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.THROW)) {
            E2eSupport.takeResult(menu, player, type);
        }
        // Button 1: the owned spyglass is in the first hotbar slot.
        menu.clicked(0, 1, ClickType.SWAP, player);
        helper.assertTrue(
                menu.getCarried().isEmpty() && E2eSupport.count(player, Items.SPYGLASS) == 1,
                "a refused craft should give nothing and take nothing");
        helper.assertTrue(menu.getSlot(1).getItem().is(Items.AMETHYST_SHARD), "a refused craft should keep the ingredients");

        E2eSupport.grant(player, E2eStages.RECIPE_SPYGLASS);
        E2eSupport.takeResult(menu, player, ClickType.PICKUP);
        helper.assertTrue(menu.getCarried().is(Items.SPYGLASS), "the result should be taken once unlocked");
        helper.succeed();
    }

    /** The grid of another mod only posts the event. Equal stacks do not merge here, so each one can be told apart. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void craftedEvent_removesOnlyItsOutput(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ItemStack owned = new ItemStack(Items.SPYGLASS);
        ItemStack crafted = new ItemStack(Items.SPYGLASS);
        player.getInventory().setItem(0, owned);
        player.getInventory().setItem(5, crafted);
        E2eSupport.fireCrafted(player, crafted, spyglassGrid());
        helper.assertTrue(player.getInventory().getItem(5).isEmpty(), "the crafted stack should be removed");
        helper.assertTrue(player.getInventory().getItem(0) == owned, "the owned stack should stay");
        E2eSupport.fireCrafted(player, new ItemStack(Items.SPYGLASS), spyglassGrid());
        helper.assertTrue(
                player.getInventory().getItem(0) == owned && owned.getCount() == 1,
                "an output that is not in the inventory yet should not cost an owned stack");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void inventoryGrid_hidesLockedPlanks(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        var menu = E2eSupport.fillInventoryGrid(player, new ItemStack(Items.BIRCH_LOG));
        helper.assertTrue(menu.getSlot(0).getItem().isEmpty(), "the 2x2 grid should hide locked birch planks");
        E2eSupport.grant(player, E2eStages.PLANKS);
        menu.getSlot(1).set(new ItemStack(Items.BIRCH_LOG));
        helper.assertTrue(menu.getSlot(0).getItem().is(Items.BIRCH_PLANKS), "unlocked birch planks should show in the 2x2 grid");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void altSpyglass_craftsWhileVanillaRecipeLocked(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ItemStack[] vanilla = spyglassGrid();
        helper.assertTrue(E2eSupport.craft(player, vanilla).isEmpty(), "the vanilla spyglass recipe should be blocked");
        ItemStack[] alt = E2eSupport.grid(new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.AMETHYST_SHARD));
        helper.assertTrue(
                E2eSupport.craft(player, alt).is(Items.SPYGLASS),
                "a different spyglass recipe should still craft");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void planksTag_blocksOakAndBirchOutputs(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        helper.assertTrue(
                E2eSupport.craft(player, E2eSupport.grid(new ItemStack(Items.OAK_LOG))).isEmpty(),
                "oak planks stay craft-locked: the oak override is pickup only");
        helper.assertTrue(
                E2eSupport.craft(player, E2eSupport.grid(new ItemStack(Items.BIRCH_LOG))).isEmpty(),
                "birch planks should be craft-locked by the planks tag");
        E2eSupport.grant(player, E2eStages.PLANKS);
        helper.assertTrue(
                E2eSupport.craft(player, E2eSupport.grid(new ItemStack(Items.OAK_LOG))).is(Items.OAK_PLANKS),
                "oak planks should craft once the stage is owned");
        helper.assertTrue(
                E2eSupport.craft(player, E2eSupport.grid(new ItemStack(Items.BIRCH_LOG))).is(Items.BIRCH_PLANKS),
                "birch planks should craft once the stage is owned");
        helper.succeed();
    }

    /** An empty result looks like a wrong recipe. Which of the two locks refused it is said too. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 60)
    public static void lockedGrid_tellsThePlayer(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined item = E2ePlayers.join(helper);
        E2ePlayers.Joined recipe = E2ePlayers.join(helper);
        E2eSupport.fillInventoryGrid(item.player(), new ItemStack(Items.BIRCH_LOG));
        placeTableAt(helper, recipe.player());
        E2eSupport.openCraftingTable(recipe.player(), spyglassGrid());
        item.drainActionBar();
        recipe.drainActionBar();
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(item.drainActionBar().equals(List.of("chapters.refused.craft")), "a locked item should be told once");
            helper.assertTrue(recipe.drainActionBar().equals(List.of("chapters.refused.recipe")), "a locked recipe should be told once");
            helper.succeed();
        });
    }

    /** A log on its way to a larger recipe makes planks for a moment, and a stage may come before the message. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 60)
    public static void lockedGrid_isQuietWhenItChangesOrOpens(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined passing = E2ePlayers.join(helper);
        E2ePlayers.Joined granted = E2ePlayers.join(helper);
        E2ePlayers.Joined closing = E2ePlayers.join(helper);
        var menu = E2eSupport.fillInventoryGrid(passing.player(), new ItemStack(Items.BIRCH_LOG));
        E2eSupport.fillInventoryGrid(granted.player(), new ItemStack(Items.BIRCH_LOG));
        placeTableAt(helper, closing.player());
        E2eSupport.openCraftingTable(closing.player(), spyglassGrid());
        helper.runAfterDelay(3, () -> {
            menu.getSlot(2).set(new ItemStack(Items.DIRT));
            E2eSupport.grant(granted.player(), E2eStages.PLANKS);
            closing.player().closeContainer();
        });
        helper.runAfterDelay(25, () -> {
            for (E2ePlayers.Joined joined : List.of(passing, granted, closing)) {
                helper.assertTrue(
                        joined.drainActionBar().stream().noneMatch(key -> key.equals("chapters.refused.craft") || key.equals("chapters.refused.recipe")),
                        "nothing is refused any more, so nothing should be said");
            }
            helper.succeed();
        });
    }

    /** The game closes the menu of a table that is not there on the next tick. */
    private static void placeTableAt(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().setBlockAndUpdate(player.blockPosition(), Blocks.CRAFTING_TABLE.defaultBlockState());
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
