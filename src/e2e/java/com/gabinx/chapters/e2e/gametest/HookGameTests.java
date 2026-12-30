package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.event.CraftingHandler;
import com.gabinx.chapters.hook.HookCheck;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

//? if >=26 {
/*import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
*///?}

/** The hooks in game code: that they are all in place here, and what happens when one is not, or when it is left by a throw. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class HookGameTests {
    /** No injector is required any more, so this is what tells a wrong target after a NeoForge or Mekanism update. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void everyHookFoundItsPlace(GameTestHelper helper) {
        helper.assertTrue(HookCheck.missingAtStartup().isEmpty(), "missing hooks: " + HookCheck.missingAtStartup());
        helper.succeed();
    }

    /** A grid that shows a locked result, as if {@code CraftingMenuMixin} had found no place. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void shownLockedResult_isStillRefused(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ItemStack[] grid = new ItemStack[9];
        grid[0] = new ItemStack(Items.AMETHYST_SHARD);
        grid[3] = new ItemStack(Items.COPPER_INGOT);
        grid[6] = new ItemStack(Items.COPPER_INGOT);
        CraftingMenu menu = E2eSupport.openCraftingTable(player, grid);
        helper.assertTrue(menu.getSlot(0).getItem().isEmpty(), "the mixin should hide the spyglass in this run");
        ResultContainer result = (ResultContainer) menu.getSlot(0).container;
        //? if <26 {
        result.setRecipeUsed(player.level().getServer().getRecipeManager()
                .byKey(ResourceLocation.withDefaultNamespace("spyglass")).orElseThrow());
        //?} else {
        /*result.setRecipeUsed(player.level().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, ResourceLocation.withDefaultNamespace("spyglass"))).orElseThrow());
        *///?}
        result.setItem(0, new ItemStack(Items.SPYGLASS));

        for (ClickType click : List.of(ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.THROW, ClickType.SWAP)) {
            helper.assertTrue(CraftingHandler.refusesTake(menu, 0, click, player), click + " should be refused");
        }

        // Last resort, for a grid that asks nobody before it hands the output over.
        ItemStack crafted = result.removeItemNoUpdate(0);
        menu.setCarried(crafted);
        CraftingHandler.onCrafted(new PlayerEvent.ItemCraftedEvent(player, crafted, menu.getSlot(1).container));
        helper.assertTrue(menu.getCarried().isEmpty(), "the crafted event should take the output back");

        E2eSupport.grant(player, E2eStages.RECIPE_SPYGLASS);
        ItemStack allowed = new ItemStack(Items.SPYGLASS);
        menu.setCarried(allowed);
        NeoForge.EVENT_BUS.post(new PlayerEvent.ItemCraftedEvent(player, allowed, menu.getSlot(1).container));
        helper.assertTrue(menu.getCarried() == allowed, "an unlocked output should stay");
        helper.succeed();
    }

    /** The grid of another mod takes its ingredients after the craft was announced, when the output is already gone. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void removedOutput_givesTheIngredientsBack(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ItemStack[] grid = new ItemStack[9];
        grid[0] = new ItemStack(Items.AMETHYST_SHARD);
        grid[3] = new ItemStack(Items.COPPER_INGOT, 5);
        grid[6] = new ItemStack(Items.COPPER_INGOT, 5);
        CraftingMenu menu = E2eSupport.openCraftingTable(player, grid);
        Container matrix = menu.getSlot(1).container;
        ServerTickEvent.Post endOfTick = new ServerTickEvent.Post(() -> true, player.level().getServer());

        craftLocked(player, menu);
        // The last slot is left alone: a grid that takes nothing must not gain anything.
        matrix.removeItem(0, 1);
        matrix.removeItem(3, 1);
        CraftingHandler.onServerTick(endOfTick);
        CraftingHandler.onServerTick(endOfTick);
        helper.assertTrue(
                matrix.getItem(0).is(Items.AMETHYST_SHARD) && matrix.getItem(0).getCount() == 1
                        && matrix.getItem(3).getCount() == 5 && matrix.getItem(6).getCount() == 5,
                "each ingredient that was taken should come back once");

        craftLocked(player, menu);
        matrix.removeItem(3, 1);
        // Empties the slot in the same tick: the refund comes first, so all five are on the cursor and none after.
        menu.clicked(4, 0, ClickType.PICKUP, player);
        CraftingHandler.onServerTick(endOfTick);
        helper.assertTrue(menu.getCarried().getCount() == 5 && matrix.getItem(3).isEmpty(),
                "a click after the craft should not double an ingredient");
        helper.succeed();
    }

    /**
     * A recipe that gives something back: in the slot when the last item left it, else in the inventory. The player gets
     * the ingredients again, and keeps nothing of what came back.
     */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void removedOutput_givesBackIngredientsThatLeaveSomething(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ServerTickEvent.Post endOfTick = new ServerTickEvent.Post(() -> true, player.level().getServer());
        ItemStack[] cake = new ItemStack[9];
        for (int slot = 0; slot < 9; slot++) {
            cake[slot] = new ItemStack(slot < 3 ? Items.MILK_BUCKET : slot == 4 ? Items.EGG
                    : slot < 6 ? Items.SUGAR : Items.WHEAT);
        }
        CraftingMenu menu = E2eSupport.openCraftingTable(player, cake);
        Container matrix = menu.getSlot(1).container;
        craftLocked(player, menu, Items.CAKE);
        for (int slot = 0; slot < 9; slot++) {
            matrix.setItem(slot, slot < 3 ? new ItemStack(Items.BUCKET) : ItemStack.EMPTY);
        }
        CraftingHandler.onServerTick(endOfTick);
        for (int slot = 0; slot < 9; slot++) {
            helper.assertTrue(ItemStack.matches(matrix.getItem(slot), cake[slot].copyWithCount(1)),
                    "slot " + slot + " of the cake should be back, was " + matrix.getItem(slot));
        }

        ItemStack[] honey = new ItemStack[9];
        for (int slot : new int[] {4, 5, 7, 8}) {
            honey[slot] = new ItemStack(Items.HONEY_BOTTLE, 2);
        }
        menu = E2eSupport.openCraftingTable(player, honey);
        matrix = menu.getSlot(1).container;
        E2eSupport.give(player, Items.GLASS_BOTTLE, 1);
        craftLocked(player, menu, Items.HONEY_BLOCK);
        for (int slot : new int[] {4, 5, 7, 8}) {
            matrix.removeItem(slot, 1);
        }
        E2eSupport.give(player, Items.GLASS_BOTTLE, 4);
        CraftingHandler.onServerTick(endOfTick);
        helper.assertTrue(matrix.getItem(4).getCount() == 2 && matrix.getItem(8).getCount() == 2, "the honey should be back");
        helper.assertTrue(E2eSupport.count(player, Items.GLASS_BOTTLE) == 1, "without the bottles, but for the one of the player");
        helper.succeed();
    }

    /**
     * The order of the crafting terminal of AE2 ({@code CraftingTermSlot#craftItem}): the event first, with the grid as a
     * plain container, then the stack goes to the cursor or the inventory. src/e2eae2 has the real terminal.
     */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void outputHandedOverAfterTheEvent_isRefused(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        SimpleContainer spyglass = new SimpleContainer(9);
        spyglass.setItem(1, new ItemStack(Items.AMETHYST_SHARD));
        spyglass.setItem(4, new ItemStack(Items.COPPER_INGOT));
        spyglass.setItem(7, new ItemStack(Items.COPPER_INGOT));
        SimpleContainer planks = new SimpleContainer(9);
        planks.setItem(0, new ItemStack(Items.BIRCH_LOG));

        helper.assertTrue(handOver(player, spyglass, Items.SPYGLASS).isEmpty(), "a locked recipe should give nothing");
        helper.assertTrue(handOver(player, planks, Items.BIRCH_PLANKS).isEmpty(), "a locked item should give nothing");
        E2eSupport.grant(player, E2eStages.RECIPE_SPYGLASS);
        E2eSupport.grant(player, E2eStages.PLANKS);
        helper.assertTrue(handOver(player, spyglass, Items.SPYGLASS).is(Items.SPYGLASS), "the stage should open the recipe");
        helper.assertTrue(handOver(player, planks, Items.BIRCH_PLANKS).is(Items.BIRCH_PLANKS), "the stage should open the item");
        helper.succeed();
    }

    private static ItemStack handOver(ServerPlayer player, Container grid, Item output) {
        ItemStack crafted = new ItemStack(output);
        NeoForge.EVENT_BUS.post(new PlayerEvent.ItemCraftedEvent(player, crafted, grid));
        player.containerMenu.setCarried(crafted);
        ItemStack got = player.containerMenu.getCarried().copy();
        player.containerMenu.setCarried(ItemStack.EMPTY);
        return got;
    }

    private static void craftLocked(ServerPlayer player, CraftingMenu menu) {
        craftLocked(player, menu, Items.SPYGLASS);
    }

    private static void craftLocked(ServerPlayer player, CraftingMenu menu, Item output) {
        ItemStack crafted = new ItemStack(output);
        menu.setCarried(crafted);
        CraftingHandler.onCrafted(new PlayerEvent.ItemCraftedEvent(player, crafted, menu.getSlot(1).container));
    }

    /** A tank of another mod can throw in the middle of a transfer. Pipes must not be judged against that player after. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void throwingTank_leavesNoActorBehind(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        FluidTank broken = new FluidTank(1000) {
            @Override
            public FluidStack drain(int maxDrain, FluidAction action) {
                throw new IllegalStateException("broken tank");
            }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                throw new IllegalStateException("broken tank");
            }

            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) {
                throw new IllegalStateException("broken tank");
            }
        };
        expectThrow(helper, () -> FluidUtil.tryFillContainer(new ItemStack(Items.BUCKET), broken, 1000, player, true));
        expectPipeWorks(helper, "filling");
        expectThrow(helper, () -> FluidUtil.tryEmptyContainer(new ItemStack(Items.LAVA_BUCKET), broken, 1000, player, true));
        expectPipeWorks(helper, "emptying");
        expectThrow(helper, () -> FluidUtil.tryPlaceFluid(
                player, helper.getLevel(), InteractionHand.MAIN_HAND,
                helper.absolutePos(new BlockPos(4, 1, 4)), broken, new FluidStack(Fluids.LAVA, 1000)));
        expectPipeWorks(helper, "placing");
        helper.succeed();
    }

    private static void expectThrow(GameTestHelper helper, Runnable transfer) {
        try {
            transfer.run();
        } catch (IllegalStateException expected) {
            return;
        }
        helper.fail("the broken tank was not reached");
    }

    /** Moves water, which is locked for the player, with nobody attached. */
    private static void expectPipeWorks(GameTestHelper helper, String after) {
        FluidTank from = new FluidTank(1000);
        from.setFluid(new FluidStack(Fluids.WATER, 1000));
        FluidTank to = new FluidTank(1000);
        helper.assertTrue(
                FluidUtil.tryFluidTransfer(to, from, 1000, true).getAmount() == 1000,
                "a pipe should move water after " + after + " threw");
    }
}
